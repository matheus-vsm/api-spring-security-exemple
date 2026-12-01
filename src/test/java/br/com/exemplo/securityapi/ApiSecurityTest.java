package br.com.exemplo.securityapi;

import br.com.exemplo.securityapi.autenticacao.TokenService;
import br.com.exemplo.securityapi.perfil.Perfil;
import br.com.exemplo.securityapi.produto.ProdutoRepository;
import br.com.exemplo.securityapi.usuario.Usuario;
import br.com.exemplo.securityapi.usuario.UsuarioRepository;
import br.com.exemplo.securityapi.usuario.UsuarioService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("API de produtos com segurança real")
class ApiSecurityTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    ProdutoRepository produtos;
    @Autowired
    PasswordEncoder encoder;
    @Autowired
    TokenService tokens;

    private String token(Perfil perfil) {
        return tokens.emitir(usuario(perfil)).accessToken();
    }

    private Usuario usuario(Perfil perfil) {
        return usuarios.findByEmail(perfil.name().toLowerCase() + "@teste.com")
                .orElseGet(() -> usuarios.saveAndFlush(new Usuario(perfil.name(),
                        perfil.name().toLowerCase() + "@teste.com", encoder.encode("Senha@123"), perfil)));
    }

    private ResultActions enviar(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private Map<String, Object> novoUsuario(String email, String perfil) {
        return Map.of("nome", "Usuário de teste", "email", email, "senha", "Senha@123", "perfil", perfil);
    }

    private Map<String, Object> produto() {
        return Map.of("nome", "Monitor", "descricao", "Monitor de teste", "preco", 899.90);
    }

    @Nested
    @DisplayName("Autenticação e renovação")
    class Autenticacao {
        @Test
        @DisplayName("Login retorna dois tokens distintos e não cria sessão")
        void login() throws Exception {
            usuario(Perfil.ADMIN);
            var resultado = enviar(post("/auth/login"), Map.of("email", "ADMIN@TESTE.COM", "senha", "Senha@123"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(900))
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(header().doesNotExist("Set-Cookie")).andReturn();
            var body = json.readTree(resultado.getResponse().getContentAsString());
            assertThat(body.get("accessToken").asText()).isNotEqualTo(body.get("refreshToken").asText());
            assertThat(resultado.getRequest().getSession(false)).isNull();
        }

        @Test
        @DisplayName("Credenciais incorretas ou usuário desconhecido retornam 401")
        void credenciais() throws Exception {
            usuario(Perfil.ADMIN);
            for (String email : new String[]{"admin@teste.com", "ausente@teste.com"}) {
                enviar(post("/auth/login"), Map.of("email", email, "senha", "incorreta"))
                        .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"));
            }
        }

        @Test
        @DisplayName("Refresh emite novo par utilizável e preserva refresh anterior até expirar")
        void refresh() throws Exception {
            var antigos = tokens.emitir(usuario(Perfil.ADMIN));
            var resultado = enviar(post("/auth/refresh"), Map.of("refreshToken", antigos.refreshToken()))
                    .andExpect(status().isOk()).andReturn();
            var novos = json.readTree(resultado.getResponse().getContentAsString());
            assertThat(novos.get("accessToken").asText()).isNotEqualTo(antigos.accessToken());
            assertThat(novos.get("refreshToken").asText()).isNotEqualTo(antigos.refreshToken());
            mvc.perform(get("/produtos").header("Authorization", "Bearer " + novos.get("accessToken").asText()))
                    .andExpect(status().isOk());
            enviar(post("/auth/refresh"), Map.of("refreshToken", antigos.refreshToken())).andExpect(status().isOk());
        }

        @Test
        @DisplayName("Tokens não podem ser usados para outra finalidade")
        void tipos() throws Exception {
            var par = tokens.emitir(usuario(Perfil.ADMIN));
            mvc.perform(get("/produtos").header("Authorization", "Bearer " + par.refreshToken()))
                    .andExpect(status().isUnauthorized());
            enviar(post("/auth/refresh"), Map.of("refreshToken", par.accessToken()))
                    .andExpect(status().isUnauthorized());
            enviar(post("/auth/refresh"), Map.of("refreshToken", "invalido"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Token deixa de autenticar e renovar quando o usuário não existe mais")
        void usuarioRemovido() throws Exception {
            var usuario = usuarios.saveAndFlush(new Usuario("Temporário", "temporario@teste.com",
                    encoder.encode("Senha@123"), Perfil.CONSULTOR));
            var par = tokens.emitir(usuario);
            usuarios.deleteById(usuario.getId());
            mvc.perform(get("/produtos").header("Authorization", "Bearer " + par.accessToken()))
                    .andExpect(status().isUnauthorized());
            enviar(post("/auth/refresh"), Map.of("refreshToken", par.refreshToken())).andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Dados de login e refresh inválidos retornam 400 sem expor a senha")
        void validacao() throws Exception {
            enviar(post("/auth/login"), Map.of("email", "invalido", "senha", ""))
                    .andExpect(status().isBadRequest());
            enviar(post("/auth/refresh"), Map.of("refreshToken", "")).andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Hierarquia de perfis")
    class Hierarquia {
        @ParameterizedTest(name = "{0} consulta usando apenas seu próprio perfil")
        @EnumSource(Perfil.class)
        @DisplayName("Todos os níveis consultam produtos e herdam CONSULTOR")
        void consulta(Perfil perfil) throws Exception {
            var usuario = usuario(perfil);
            assertThat(usuario.getPerfil()).isEqualTo(perfil);
            mvc.perform(get("/produtos").header("Authorization", "Bearer " + token(perfil)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].nome").exists());
        }

        @ParameterizedTest(name = "{0} executa CRUD de produtos")
        @EnumSource(value = Perfil.class, names = {"ADMIN", "GERENTE"})
        @DisplayName("GERENTE e ADMIN criam, alteram, consultam e excluem produtos")
        void crud(Perfil perfil) throws Exception {
            String bearer = "Bearer " + token(perfil);
            var criado = enviar(post("/produtos").header("Authorization", bearer), produto())
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.preco").value(899.90)).andReturn();
            long id = json.readTree(criado.getResponse().getContentAsString()).get("id").asLong();
            enviar(put("/produtos/{id}", id).header("Authorization", bearer),
                    Map.of("nome", "Monitor atualizado", "descricao", "Novo", "preco", 999.00))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Monitor atualizado"));
            mvc.perform(get("/produtos/{id}", id).header("Authorization", bearer)).andExpect(status().isOk());
            mvc.perform(delete("/produtos/{id}", id).header("Authorization", bearer)).andExpect(status().isNoContent());
            mvc.perform(get("/produtos/{id}", id).header("Authorization", bearer)).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("CONSULTOR recebe 403 em toda escrita sem alterar o produto")
        void consultor() throws Exception {
            String bearer = "Bearer " + token(Perfil.CONSULTOR);
            long id = produtos.findAll().getFirst().getId();
            long quantidade = produtos.count();
            enviar(post("/produtos").header("Authorization", bearer), produto()).andExpect(status().isForbidden());
            enviar(put("/produtos/{id}", id).header("Authorization", bearer), produto()).andExpect(status().isForbidden());
            mvc.perform(delete("/produtos/{id}", id).header("Authorization", bearer)).andExpect(status().isForbidden());
            assertThat(produtos.count()).isEqualTo(quantidade);
            assertThat(produtos.findById(id)).isPresent();
        }

        @ParameterizedTest(name = "{0} não cadastra usuários")
        @EnumSource(value = Perfil.class, names = {"GERENTE", "CONSULTOR"})
        @DisplayName("Somente ADMIN pode atribuir qualquer perfil")
        void cadastroNegado(Perfil perfil) throws Exception {
            enviar(post("/usuarios").header("Authorization", "Bearer " + token(perfil)),
                    novoUsuario("negado@teste.com", "ADMIN")).andExpect(status().isForbidden());
            assertThat(usuarios.findByEmail("negado@teste.com")).isEmpty();
        }
    }

    @Nested
    @DisplayName("Cadastro e validação de entradas")
    class Cadastro {
        @ParameterizedTest(name = "ADMIN cadastra {0}")
        @EnumSource(Perfil.class)
        @DisplayName("Cadastro normaliza e-mail, protege senha e permite login")
        void cadastrar(Perfil perfil) throws Exception {
            String email = "novo-" + perfil.name() + "@teste.com";
            enviar(post("/usuarios").header("Authorization", "Bearer " + token(Perfil.ADMIN)), novoUsuario(email, perfil.name()))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.perfil").value(perfil.name()))
                    .andExpect(jsonPath("$.senha").doesNotExist());
            var salvo = usuarios.findByEmail(UsuarioService.normalizarEmail(email)).orElseThrow();
            assertThat(salvo.getSenha()).isNotEqualTo("Senha@123");
            assertThat(encoder.matches("Senha@123", salvo.getSenha())).isTrue();
            enviar(post("/auth/login"), Map.of("email", email, "senha", "Senha@123")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("E-mail duplicado retorna 409 mesmo com caixa diferente")
        void duplicado() throws Exception {
            usuario(Perfil.ADMIN);
            enviar(post("/usuarios").header("Authorization", "Bearer " + token(Perfil.ADMIN)),
                    novoUsuario("ADMIN@TESTE.COM", "ADMIN")).andExpect(status().isConflict());
        }

        @Test
        @DisplayName("Cadastro rejeita campos inválidos, perfil desconhecido e senha longa em bytes")
        void invalido() throws Exception {
            String bearer = "Bearer " + token(Perfil.ADMIN);
            enviar(post("/usuarios").header("Authorization", bearer),
                    Map.of("nome", "", "email", "ruim", "senha", "1", "perfil", "ADMIN"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos").isArray());
            enviar(post("/usuarios").header("Authorization", bearer), novoUsuario("a@teste.com", "FUNCIONARIO"))
                    .andExpect(status().isBadRequest());
            enviar(post("/usuarios").header("Authorization", bearer),
                    Map.of("nome", "Teste", "email", "unicode@teste.com", "senha", "漢".repeat(30), "perfil", "CONSULTOR"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Preço inválido ou formato incorreto retorna 400")
        void produtoInvalido() throws Exception {
            String bearer = "Bearer " + token(Perfil.ADMIN);
            for (double preco : new double[]{0, -1, 1.999}) {
                enviar(post("/produtos").header("Authorization", bearer),
                        Map.of("nome", "Produto", "descricao", "Teste", "preco", preco)).andExpect(status().isBadRequest());
            }
            mvc.perform(get("/produtos/abc").header("Authorization", bearer)).andExpect(status().isBadRequest());
            mvc.perform(post("/produtos").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON).content("{"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Fronteira HTTP")
    class Fronteira {
        @Test
        @DisplayName("Requisições sem autenticação válida recebem 401 em vez de redirecionamento")
        void naoAutenticado() throws Exception {
            mvc.perform(get("/produtos")).andExpect(status().isUnauthorized());
            mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized());
            for (String header : new String[]{"Bearer invalido", "Basic abc", "Bearer "}) {
                mvc.perform(get("/produtos").header("Authorization", header)).andExpect(status().isUnauthorized());
            }
        }

        @Test
        @DisplayName("Swagger é público e documenta Bearer e as operações protegidas")
        void swagger() throws Exception {
            mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
            mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                    .andExpect(jsonPath("$.paths['/usuarios'].post.security[0].bearerAuth").isArray())
                    .andExpect(jsonPath("$.paths['/produtos'].post.security[0].bearerAuth").isArray());
        }
    }
}
