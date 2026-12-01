# Guia de apresentação — Spring Security na API

Material de apoio para apresentar o exemplo: o que preparar, quais chamadas executar e quais trechos do código usar para
explicar o comportamento. Para instalar e iniciar a aplicação, consulte o [README](README.md#executar-com-docker).

## Objetivo da demonstração

Demonstrar como uma API identifica o usuário, valida um token e decide quais operações ele pode executar. O exemplo usa
produtos para tornar visíveis as permissões dos perfis ADMIN, GERENTE e CONSULTOR.

A sequência principal é: acesso sem autenticação → login → permissões por perfil → herança → renovação de acesso.

## Preparar antes da apresentação

- Inicie a API seguindo o [README](README.md#executar-com-docker) e confirme que o Swagger abre.
- Confira se a porta e as credenciais continuam com os valores padrão; se mudaram, ajuste as chamadas e o ambiente
  Postman.
- Para começar com dados limpos, reinicie apenas esta aplicação. O H2 recria o administrador e os dois produtos
  iniciais; cadastros anteriores serão descartados.
- Deixe o Swagger sem autorização aplicada para começar pelo cenário de acesso negado. Não reinicie a API depois de
  cadastrar os usuários da demonstração.
- Deixe abertos os arquivos indicados na seção [Código para explicar](#código-para-explicar).
- Se usar Postman, importe a coleção e o ambiente conforme o [README](README.md#usar-pelo-postman). O Runner executa o
  fluxo completo em ordem e cria seus próprios usuários.

Os usuários abaixo são uma sugestão para a demonstração manual. Somente o administrador existe ao iniciar a API; os
demais serão cadastrados durante o roteiro.

| Usuário               | E-mail            | Senha de demonstração | Perfil    |
|-----------------------|-------------------|-----------------------|-----------|
| Administrador inicial | admin@exemplo.com | Admin@123             | ADMIN     |
| Matheus                   | matheus@exemplo.com   | Senha@123             | GERENTE   |
| Alice                 | alice@exemplo.com | Senha@123             | CONSULTOR |

## Roteiro pelo Swagger

### 1. Consultar sem autenticação

Execute `GET /produtos` sem preencher o **Authorize**.

**Resultado esperado:** 401. Explique que a API exige uma identidade válida para acessar produtos.

### 2. Autenticar como administrador

Em `POST /auth/login`, use as credenciais iniciais do [README](README.md#primeiro-acesso). Na resposta, destaque:

- `accessToken`: será enviado nas chamadas protegidas.
- `refreshToken`: será enviado somente ao endpoint de renovação.
- `tokenType`: Bearer.
- `expiresIn`: validade do acesso em segundos; por padrão, 900.

Copie o `accessToken` e aplique-o em **Authorize**, sem escrever o prefixo `Bearer`. Execute `GET /produtos` novamente.

**Resultado esperado:** 200, com Teclado e Mouse. A requisição passa a incluir o header de autenticação.

### 3. Cadastrar os outros perfis

Como ADMIN, envie em `POST /usuarios`:

```json
{
  "nome": "Matheus",
  "email": "matheus@exemplo.com",
  "senha": "Senha@123",
  "perfil": "GERENTE"
}
```

Depois cadastre o CONSULTOR:

```json
{
  "nome": "Alice",
  "email": "alice@exemplo.com",
  "senha": "Senha@123",
  "perfil": "CONSULTOR"
}
```

**Resultado esperado:** 201 em ambos os cadastros, sem senha na resposta. Cada usuário recebe um único perfil. Se o
e-mail já existir, a API retorna 409; use outro e-mail ou prepare uma instância limpa antes da apresentação.

### 4. Demonstrar as permissões do CONSULTOR

Faça login como Alice. Substitua a autorização do Swagger pelo `accessToken` desse login; use **Remove authorization**
antes de aplicar o novo valor, caso necessário.

| Chamada                                           | Resultado esperado | O que explicar                                    |
|---------------------------------------------------|--------------------|---------------------------------------------------|
| `GET /produtos`                                   | 200                | CONSULTOR pode consultar.                         |
| `POST /produtos`, com o exemplo válido do README  | 403                | CONSULTOR não pode criar produtos.                |
| `POST /usuarios`, com dados válidos e e-mail novo | 403                | Estar autenticado não permite cadastrar usuários. |

Use corpos válidos para que a demonstração destaque a autorização. Guarde a diferença: 401 é falta de autenticação
válida; 403 é falta de permissão.

### 5. Demonstrar as permissões do GERENTE

Faça login como Matheus e substitua o token no **Authorize**.

1. Consulte os produtos: 200.
2. Cadastre um produto usando o [exemplo do README](README.md#cadastrar-ou-alterar-produto): 201. Anote o `id`
   retornado.
3. Altere esse produto com `PUT /produtos/{id}`: 200.
4. Consulte-o com `GET /produtos/{id}`: 200.
5. Exclua-o com `DELETE /produtos/{id}`: 204.
6. Consulte o produto excluído: 404.
7. Tente cadastrar um usuário com corpo válido: 403.

Explique que GERENTE herda a consulta de CONSULTOR e acrescenta a escrita de produtos. O cadastro de usuários continua
restrito a ADMIN.

### 6. Explicar a herança do ADMIN

Volte ao login de ADMIN e atualize a autorização. Consulte e cadastre um produto.

**Resultado esperado:** 200 na consulta e 201 no cadastro. O ADMIN passa pelas regras de CONSULTOR e GERENTE usando
apenas seu próprio perfil.

Abra `SecurityConfig.roleHierarchy()` e as anotações de `ProdutoController`. Aponte que a escrita exige
`hasRole('GERENTE')`; a hierarquia permite ADMIN nessa mesma regra.

### 7. Renovar o acesso

Guarde o `refreshToken` de um login e envie-o em `POST /auth/refresh`, seguindo
o [formato do README](README.md#renovar-o-acesso).

**Resultado esperado:** 200 com um novo par de tokens. Aplique o novo `accessToken` no **Authorize** e consulte
produtos: 200.

Não é necessário esperar quinze minutos para demonstrar a renovação. Explique que o refresh anterior continua válido até
expirar; este exemplo não implementa revogação.

Para mostrar a separação entre os tipos, aplique um refresh token no **Authorize** e consulte produtos: 401. Ao enviar
um token de acesso no campo `refreshToken`, a renovação também retorna 401. Depois restaure um token de acesso válido.

## Como explicar o fluxo no código

### Login

```text
POST /auth/login
  → AuthenticationManager / DaoAuthenticationProvider
  → UsuarioService (UserDetailsService)
  → consulta ao banco e comparação BCrypt
  → TokenService
  → token de acesso + refresh token
```

A senha recebida é comparada com um hash; ela não é devolvida na resposta. O Spring Security verifica as credenciais
antes da emissão dos tokens.

### Chamada protegida

```text
Authorization: Bearer <accessToken>
  → FiltroTokenAcesso
  → valida assinatura, emissor, expiração e tipo
  → consulta usuário e perfil no banco
  → preenche SecurityContext
  → @PreAuthorize avalia a permissão e a hierarquia
  → controller / service / repository
```

Autenticação responde quem está fazendo a chamada. Autorização decide se essa pessoa pode executar a operação. A regra
geral `authenticated()` exige login; as anotações dos métodos definem os perfis permitidos.

### Renovação

O endpoint recebe o refresh no corpo e valida sua finalidade antes de consultar o usuário e emitir novos tokens. O
identificador único diferencia cada token, mas não implementa revogação por si só.

## Código para explicar

Os links partem da raiz deste repositório. A ordem abaixo acompanha o fluxo apresentado.

| Arquivo                                                                                                     | O que destacar                                                                        |
|-------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------|
| [SecurityConfig](src/main/java/br/com/exemplo/securityapi/security/SecurityConfig.java)                     | Rotas públicas, stateless, filtro, BCrypt e a hierarquia aplicada ao `@PreAuthorize`. |
| [AutenticacaoController](src/main/java/br/com/exemplo/securityapi/autenticacao/AutenticacaoController.java) | Entrada do login, `AuthenticationManager`, refresh e resposta sem cache.              |
| [UsuarioService](src/main/java/br/com/exemplo/securityapi/usuario/UsuarioService.java)                      | `UserDetailsService`, criação do hash, e-mail único e uma autoridade por usuário.     |
| [TokenService](src/main/java/br/com/exemplo/securityapi/autenticacao/TokenService.java)                     | Claims, HMAC256, expiração, finalidade e relógio usado nos testes.                    |
| [FiltroTokenAcesso](src/main/java/br/com/exemplo/securityapi/security/FiltroTokenAcesso.java)               | Bearer, consulta ao usuário e preenchimento do contexto da requisição.                |
| [ProdutoController](src/main/java/br/com/exemplo/securityapi/produto/ProdutoController.java)                | Consulta exige CONSULTOR; escrita exige GERENTE.                                      |
| [UsuarioController](src/main/java/br/com/exemplo/securityapi/usuario/UsuarioController.java)                | Cadastro exige ADMIN.                                                                 |
| [TratadorErros](src/main/java/br/com/exemplo/securityapi/erro/TratadorErros.java)                           | Erros de autenticação, autorização, validação e negócio.                              |
| [ApiSecurityTest](src/test/java/br/com/exemplo/securityapi/ApiSecurityTest.java)                            | Cenários HTTP com filtros reais e testes de permissões dos três perfis.               |
| [TokenServiceTest](src/test/java/br/com/exemplo/securityapi/autenticacao/TokenServiceTest.java)             | Expiração com relógio controlado, assinatura, emissor e finalidade.                   |

## Pontos para deixar claros

- **JWT assinado não significa conteúdo criptografado.** O token carrega identificação e metadados; a assinatura é
  verificada antes do uso. O perfil atual vem do banco.
- **Stateless não significa ausência de banco.** A API não mantém uma sessão HTTP entre chamadas, mas consulta o usuário
  durante a autenticação de cada requisição.
- **A hierarquia evita repetir perfis.** ADMIN tem uma autoridade armazenada; a avaliação das permissões inclui GERENTE
  e CONSULTOR.
- **O CSRF está desabilitado para este modelo.** A API autentica por token no header, sem cookies de autenticação. Essa
  configuração deve ser revista se o modelo de autenticação mudar.
- **Remove authorization no Swagger limpa o envio do token pelo cliente.** Não revoga o token no servidor e não equivale
  a um endpoint de logout.
- **O exemplo tem limites intencionais.** Não há revogação, recuperação de senha nem persistência durável. Mantenha a
  explicação alinhada à seção [Limites do exemplo](README.md#limites-do-exemplo).

## Se algo interromper a demonstração

Para problemas de inicialização, porta, 401 ou 403 inesperados, use a
seção [Problemas comuns](README.md#problemas-comuns). Não reinicie a aplicação para corrigir apenas um token expirado:
tente renovar o acesso ou faça login novamente, preservando os usuários e produtos da demonstração.

Se faltar tempo para percorrer as chamadas manualmente, execute a coleção Postman pelo Runner. Ela mostra os cenários de
sucesso e erro e a renovação; depois abra o código da hierarquia e de um controller para relacionar os resultados às
regras.
