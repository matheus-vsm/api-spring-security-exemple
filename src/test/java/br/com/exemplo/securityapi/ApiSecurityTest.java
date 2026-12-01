package br.com.exemplo.securityapi;

import br.com.exemplo.securityapi.autenticacao.TokenService;
import br.com.exemplo.securityapi.carro.CarroRepository;
import br.com.exemplo.securityapi.perfil.Perfil;
import br.com.exemplo.securityapi.usuario.Usuario;
import br.com.exemplo.securityapi.usuario.UsuarioRepository;
import br.com.exemplo.securityapi.usuario.UsuarioService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("API de carros com segurança real")
class ApiSecurityTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    CarroRepository carros;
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

    private Map<String, Object> carro() {
        return Map.of("marca", "Toyota", "modelo", "Corolla", "ano", 2025,
                "valor", 120000.00, "condicao", "USADO");
    }

    static Stream<Arguments> carrosInvalidos() {
        return Stream.of(
                Arguments.of("marca ausente", "marca", null),
                Arguments.of("marca em branco", "marca", " "),
                Arguments.of("marca longa", "marca", "a".repeat(101)),
                Arguments.of("modelo ausente", "modelo", null),
                Arguments.of("modelo em branco", "modelo", " "),
                Arguments.of("modelo longo", "modelo", "a".repeat(101)),
                Arguments.of("ano ausente", "ano", null),
                Arguments.of("ano abaixo do limite", "ano", 1885),
                Arguments.of("ano acima do limite", "ano", 2101),
                Arguments.of("valor ausente", "valor", null),
                Arguments.of("valor zero", "valor", 0),
                Arguments.of("valor negativo", "valor", -1),
                Arguments.of("valor com três casas", "valor", 1.999),
                Arguments.of("valor acima do limite", "valor", 10000000000L),
                Arguments.of("condição ausente", "condicao", null),
                Arguments.of("condição desconhecida", "condicao", "SEMINOVO")
        );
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
            mvc.perform(get("/carros").header("Authorization", "Bearer " + novos.get("accessToken").asText()))
                    .andExpect(status().isOk());
            enviar(post("/auth/refresh"), Map.of("refreshToken", antigos.refreshToken())).andExpect(status().isOk());
        }

        @Test
        @DisplayName("Tokens não podem ser usados para outra finalidade")
        void tipos() throws Exception {
            var par = tokens.emitir(usuario(Perfil.ADMIN));
            mvc.perform(get("/carros").header("Authorization", "Bearer " + par.refreshToken()))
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
                    encoder.encode("Senha@123"), Perfil.VENDEDOR));
            var par = tokens.emitir(usuario);
            usuarios.deleteById(usuario.getId());
            mvc.perform(get("/carros").header("Authorization", "Bearer " + par.accessToken()))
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
        @DisplayName("Todos os níveis consultam carros e herdam VENDEDOR")
        void consulta(Perfil perfil) throws Exception {
            var usuario = usuario(perfil);
            assertThat(usuario.getPerfil()).isEqualTo(perfil);
            mvc.perform(get("/carros").header("Authorization", "Bearer " + token(perfil)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].marca").value("Toyota"));
        }

        @ParameterizedTest(name = "{0} executa CRUD de carros")
        @EnumSource(value = Perfil.class, names = {"ADMIN", "GERENTE"})
        @DisplayName("GERENTE e ADMIN criam, alteram, consultam e excluem carros")
        void crud(Perfil perfil) throws Exception {
            String bearer = "Bearer " + token(perfil);
            var criado = enviar(post("/carros").header("Authorization", bearer), carro())
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.marca").value("Toyota"))
                    .andExpect(jsonPath("$.modelo").value("Corolla"))
                    .andExpect(jsonPath("$.ano").value(2025))
                    .andExpect(jsonPath("$.valor").value(120000.00))
                    .andExpect(jsonPath("$.condicao").value("USADO")).andReturn();
            long id = json.readTree(criado.getResponse().getContentAsString()).get("id").asLong();
            assertThat(criado.getResponse().getHeader("Location")).isEqualTo("http://localhost/carros/" + id);
            enviar(put("/carros/{id}", id).header("Authorization", bearer),
                    Map.of("marca", "Toyota", "modelo", "Corolla Cross", "ano", 2026,
                            "valor", 180000.00, "condicao", "NOVO"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.modelo").value("Corolla Cross"));
            mvc.perform(get(criado.getResponse().getHeader("Location")).header("Authorization", bearer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.modelo").value("Corolla Cross"))
                    .andExpect(jsonPath("$.ano").value(2026))
                    .andExpect(jsonPath("$.valor").value(180000.00))
                    .andExpect(jsonPath("$.condicao").value("NOVO"));
            mvc.perform(delete("/carros/{id}", id).header("Authorization", bearer)).andExpect(status().isNoContent());
            mvc.perform(get("/carros/{id}", id).header("Authorization", bearer)).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("VENDEDOR recebe 403 em toda escrita sem alterar o carro")
        void vendedor() throws Exception {
            String bearer = "Bearer " + token(Perfil.VENDEDOR);
            long id = carros.findAll().getFirst().getId();
            long quantidade = carros.count();
            enviar(post("/carros").header("Authorization", bearer), carro()).andExpect(status().isForbidden());
            enviar(put("/carros/{id}", id).header("Authorization", bearer), carro()).andExpect(status().isForbidden());
            mvc.perform(delete("/carros/{id}", id).header("Authorization", bearer)).andExpect(status().isForbidden());
            assertThat(carros.count()).isEqualTo(quantidade);
            assertThat(carros.findById(id)).isPresent();
        }

        @ParameterizedTest(name = "{0} não cadastra usuários")
        @EnumSource(value = Perfil.class, names = {"GERENTE", "VENDEDOR"})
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
            var criado = enviar(post("/usuarios").header("Authorization", "Bearer " + token(Perfil.ADMIN)), novoUsuario(email, perfil.name()))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.perfil").value(perfil.name()))
                    .andExpect(jsonPath("$.senha").doesNotExist()).andReturn();
            long id = json.readTree(criado.getResponse().getContentAsString()).get("id").asLong();
            assertThat(criado.getResponse().getHeader("Location")).isEqualTo("http://localhost/usuarios/" + id);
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
                    Map.of("nome", "Teste", "email", "unicode@teste.com", "senha", "漢".repeat(30), "perfil", "VENDEDOR"))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("br.com.exemplo.securityapi.ApiSecurityTest#carrosInvalidos")
        @DisplayName("Campos inválidos do carro retornam 400 sem persistir")
        void carroInvalido(String cenario, String campo, Object valor) throws Exception {
            var dados = new HashMap<>(carro());
            dados.put(campo, valor);
            long quantidade = carros.count();
            enviar(post("/carros").header("Authorization", "Bearer " + token(Perfil.ADMIN)), dados)
                    .andExpect(status().isBadRequest());
            assertThat(carros.count()).isEqualTo(quantidade);
        }

        @Test
        @DisplayName("Identificador inválido ou JSON incompleto retorna 400")
        void formatoInvalido() throws Exception {
            String bearer = "Bearer " + token(Perfil.ADMIN);
            mvc.perform(get("/carros/abc").header("Authorization", bearer)).andExpect(status().isBadRequest());
            mvc.perform(post("/carros").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON).content("{"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Fronteira HTTP")
    class Fronteira {
        @Test
        @DisplayName("Requisições sem autenticação válida recebem 401 em vez de redirecionamento")
        void naoAutenticado() throws Exception {
            mvc.perform(get("/carros")).andExpect(status().isUnauthorized());
            mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized());
            for (String header : new String[]{"Bearer invalido", "Basic abc", "Bearer "}) {
                mvc.perform(get("/carros").header("Authorization", header)).andExpect(status().isUnauthorized());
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
                    .andExpect(jsonPath("$.paths['/carros'].post.security[0].bearerAuth").isArray())
                    .andExpect(jsonPath("$.components.schemas.CarroRequest.properties.marca").exists())
                    .andExpect(jsonPath("$.components.schemas.CarroRequest.properties.modelo").exists())
                    .andExpect(jsonPath("$.components.schemas.CarroRequest.properties.ano").exists())
                    .andExpect(jsonPath("$.components.schemas.CarroRequest.properties.valor").exists())
                    .andExpect(jsonPath("$.components.schemas.CarroRequest.properties.condicao").exists());
        }
    }
}
