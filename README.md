# API de produtos com Spring Security

Exemplo didático com **Java 25, Spring Boot 4.2.0, Spring Security 7, JWT, refresh token e H2 em memória**. A aplicação
permite apresentar autenticação e autorização em uma API concreta pelo Swagger ou Postman.

## Executar com Docker (recomendado)

É necessário apenas **Docker com Docker Compose**. No Windows ou macOS, instale e abra
o [Docker Desktop](https://www.docker.com/products/docker-desktop/). No Windows, use o modo de containers Linux. Não é
necessário instalar Java, Maven ou banco na máquina.

1. Baixe ou clone este projeto e abra um terminal na pasta que contém `compose.yaml`.
2. Confira se o Docker está iniciado:

   ```shell
   docker version
   docker compose version
   ```

3. Construa a imagem e inicie a API em segundo plano:

   ```shell
   docker compose up -d --build
   ```

   A primeira execução baixa as imagens e dependências, compila o projeto com Java 25 e executa os testes. As execuções
   seguintes reaproveitam o cache. O Dockerfile usa a imagem
   oficial [Eclipse Temurin](https://hub.docker.com/_/eclipse-temurin) para compilar com JDK 25 e executar com JRE 25,
   com usuário sem privilégios de root.

4. Acompanhe a inicialização:

   ```shell
   docker compose logs -f api
   ```

   Aguarde a mensagem `Started SecurityApiApplication`. Use `Ctrl+C` para sair dos logs; a API continuará rodando.

5. Abra o [Swagger](http://localhost:8080/swagger-ui.html) e faça login em `POST /auth/login` com `admin@exemplo.com` /
   `Admin@123`. Copie o `accessToken`, clique em **Authorize** e cole apenas o token. O roteiro completo está mais
   abaixo.

Para ver o estado da aplicação e para encerrá-la:

```shell
docker compose ps
docker compose down
```

Após alterar o código, execute novamente `docker compose up -d --build`. O H2 fica em memória: parar, reiniciar ou
recriar o container descarta os usuários e produtos cadastrados e restaura os dados iniciais. Não há volume de banco
para configurar.

### Se a porta 8080 estiver ocupada

Encerre a instância Java que está usando a porta ou crie um arquivo `.env` ao lado de `compose.yaml` com:

```dotenv
API_PORT=8081
```

Em seguida, execute `docker compose up -d --build` e
acesse [Swagger na porta 8081](http://localhost:8081/swagger-ui.html). No Postman, ajuste `baseUrl` para
`http://localhost:8081`. `API_PORT` altera a porta da máquina; a API continua usando 8080 dentro do container.

### Configuração opcional pelo Docker Compose

O Compose lê as variáveis do arquivo `.env` na raiz. Por exemplo:

```dotenv
API_PORT=8080
DEMO_ADMIN_EMAIL=admin@exemplo.com
DEMO_ADMIN_PASSWORD=Admin@123
JWT_SECRET=segredo-de-exemplo-com-pelo-menos-32-caracteres
JWT_ACCESS_TTL=15m
JWT_REFRESH_TTL=2h
```

Esse arquivo é local e fica fora do contexto de build. Após alterá-lo, execute `docker compose up -d` para recriar a
configuração do container. Ajuste também o ambiente Postman se mudar as credenciais. Os valores padrão são de
demonstração; para compartilhar a instância em uma rede, configure credenciais e segredo próprios. Outras pessoas na
rede podem acessar `http://IP-DA-MAQUINA:8080/swagger-ui.html` se a rede e o firewall permitirem.

### Usar somente o Dockerfile

Se preferir executar sem Compose:

```shell
docker build -t exemplo-spring-security:local .
docker run --rm --name security-demo -p 8080:8080 exemplo-spring-security:local
```

Nesse modo, os logs aparecem no terminal e `Ctrl+C` encerra a aplicação. Para encerrar por outro terminal, use
`docker stop security-demo`. Você pode passar as variáveis da seção de configuração com `-e NOME=valor` no `docker run`.

## Executar com Java local

Instale o JDK 25 e configure `JAVA_HOME` para esse JDK. Não é necessário instalar Maven nem banco de dados; o Maven
Wrapper baixa as dependências na primeira execução.

Em PowerShell, na raiz do projeto:

```powershell
java -version
.\mvnw.cmd spring-boot:run
```

Neste computador, se o terminal ainda estiver com Java 21, selecione o JDK 25 para a sessão:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.0.3'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd spring-boot:run
```

Abra o [Swagger local](http://localhost:8080/swagger-ui.html). O [OpenAPI em JSON](http://localhost:8080/v3/api-docs)
também é público. Para encerrar, pressione `Ctrl+C` no terminal da aplicação.

O H2 inicia junto com a aplicação e recria todos os dados a cada execução. Há dois produtos iniciais e apenas este
usuário:

| E-mail            | Senha de demonstração | Perfil |
|-------------------|-----------------------|--------|
| admin@exemplo.com | Admin@123             | ADMIN  |

Essas credenciais e o segredo padrão são exclusivos desta demonstração local. O console web do H2 fica desabilitado.

## Perfis e herança de permissões

```text
ADMIN
  └── GERENTE
        └── CONSULTOR
```

Cada usuário possui **um perfil**. A hierarquia do Spring Security concede as permissões dos níveis inferiores durante a
autorização.

| Operação                             | CONSULTOR | GERENTE | ADMIN |
|--------------------------------------|:---------:|:-------:|:-----:|
| Listar e consultar produtos          |    Sim    |   Sim   |  Sim  |
| Criar, alterar e excluir produtos    |     —     |   Sim   |  Sim  |
| Cadastrar usuários e atribuir perfil |     —     |    —    |  Sim  |

Os perfis são fixos: `ADMIN`, `GERENTE` e `CONSULTOR`. Somente ADMIN cadastra usuários; não há cadastro público nem CRUD
de perfis.

## Como a segurança funciona

1. `POST /auth/login` recebe e-mail e senha. O `AuthenticationManager` usa o `UsuarioService` para localizar o usuário e
   compara a senha com seu hash BCrypt.
2. O `TokenService` emite um token de acesso e um refresh token, assinados com HMAC256. Cada token contém identificação
   do usuário, emissor, tipo, emissão, expiração e identificador único.
3. Nas chamadas protegidas, `FiltroTokenAcesso` valida o token enviado em `Authorization: Bearer <accessToken>` e
   consulta o usuário no banco. Ele preenche o contexto de autenticação da requisição com o perfil atual.
4. `@PreAuthorize` verifica a permissão exigida no controller. A hierarquia permite que ADMIN passe em
   `hasRole('GERENTE')` e `hasRole('CONSULTOR')`.
5. `POST /auth/refresh` recebe um refresh token válido no corpo e retorna um novo par de tokens. O usuário também é
   consultado novamente no banco.

A API é stateless: não usa sessão HTTP nem autenticação por cookies. Por isso o CSRF está desabilitado. Login e refresh
retornam `Cache-Control: no-store`. Os DTOs de resposta de usuários nunca incluem senha ou hash.

O token de acesso expira em **15 minutos** e o refresh em **2 horas** por padrão. Um refresh não serve para acessar
produtos e um token de acesso não serve para renovar tokens.

**Limite intencional:** emitir um novo par não revoga o refresh anterior, que permanece válido até expirar. Não há
revogação de tokens, logout ou recuperação de senha neste exemplo.

## Endpoints

| Método | Rota             | Acesso                        |
|--------|------------------|-------------------------------|
| POST   | `/auth/login`    | Público, com credenciais      |
| POST   | `/auth/refresh`  | Refresh token válido no corpo |
| POST   | `/usuarios`      | ADMIN                         |
| GET    | `/produtos`      | CONSULTOR e superiores        |
| GET    | `/produtos/{id}` | CONSULTOR e superiores        |
| POST   | `/produtos`      | GERENTE e ADMIN               |
| PUT    | `/produtos/{id}` | GERENTE e ADMIN               |
| DELETE | `/produtos/{id}` | GERENTE e ADMIN               |

Login:

```json
{
  "email": "admin@exemplo.com",
  "senha": "Admin@123"
}
```

A resposta contém `accessToken`, `refreshToken`, `tokenType` e `expiresIn` (segundos de validade do acesso).

Cadastro de usuário pelo ADMIN:

```json
{
  "nome": "Ana",
  "email": "ana@exemplo.com",
  "senha": "Senha@123",
  "perfil": "GERENTE"
}
```

Produto:

```json
{
  "nome": "Monitor",
  "descricao": "Monitor de 24 polegadas",
  "preco": 899.90
}
```

Refresh:

```json
{
  "refreshToken": "cole-aqui-o-refresh-token"
}
```

E-mails são normalizados para minúsculas e são únicos. Senhas exigem de 8 a 64 caracteres e até 72 bytes em UTF-8 por
causa do BCrypt. Nome e descrição são obrigatórios; o preço deve ser positivo e ter até duas casas decimais.

| Código | Significado                                           |
|--------|-------------------------------------------------------|
| 400    | Dados inválidos                                       |
| 401    | Credenciais ou token ausentes, inválidos ou expirados |
| 403    | Usuário autenticado, com perfil insuficiente          |
| 404    | Produto inexistente                                   |
| 409    | E-mail já cadastrado                                  |

## Roteiro para apresentar pelo Swagger

1. Consulte `GET /produtos` sem autenticar: a resposta será **401**.
2. Faça login como ADMIN e copie o `accessToken`. Clique em **Authorize** e cole apenas o token, sem o prefixo `Bearer`.
3. Cadastre um GERENTE e um CONSULTOR em `POST /usuarios`. Mostre que a resposta não expõe a senha.
4. Como ADMIN, consulte e cadastre produtos. Explique a herança: o ADMIN tem apenas seu próprio perfil cadastrado.
5. Faça login como CONSULTOR, substitua o token no **Authorize** e consulte produtos: **200**. Tente cadastrar produto
   ou usuário: **403**.
6. Faça login como GERENTE, substitua o token e execute o CRUD de produtos. Tente cadastrar usuário: **403**.
7. Envie um refresh token em `POST /auth/refresh`. Substitua o token no **Authorize** pelo novo `accessToken` e consulte
   produtos novamente.
8. Mostre a diferença entre **401** (não autenticado) e **403** (autenticado sem permissão).

## Coleção Postman

Importe os dois arquivos e selecione o ambiente **Spring Security — Local**:

- [Coleção](postman/spring-security.postman_collection.json)
- [Ambiente local](postman/local.postman_environment.json)

Execute a coleção inteira em ordem pelo Collection Runner. Ela cria e-mails únicos por execução, captura os tokens
automaticamente e verifica respostas de sucesso e de erro. Pode ser repetida na mesma instância. Os JSONs distribuídos
não contêm tokens emitidos.

Com o Postman CLI instalado e a aplicação já iniciada:

```powershell
postman collection run postman/spring-security.postman_collection.json -e postman/local.postman_environment.json --no-report-events
```

A execução usa arquivos locais; não requer publicar a coleção. O CLI pode informar que não publicou resultados por falta
de login, mesmo quando todas as verificações locais passam. Caso altere as credenciais iniciais ou a porta, ajuste o
ambiente Postman.

## Testes e build

```powershell
.\mvnw.cmd verify
```

Os testes exercitam a cadeia real de filtros via MockMvc, login, cadastro, hash BCrypt, renovação, validações e
permissões de cada perfil. Os testes de JWT usam um relógio controlado para conferir expiração sem aguardar quinze
minutos. O build também gera um JAR executável:

```powershell
java -jar target/spring-security-api-1.0.0-SNAPSHOT.jar
```

No Windows, encerre a execução desse JAR antes de gerar outro build, pois o arquivo fica aberto pelo Java. Para
desenvolver enquanto a API está iniciada, prefira `spring-boot:run`.

## Configuração

| Variável              | Padrão local                                                       |
|-----------------------|--------------------------------------------------------------------|
| `API_PORT`            | `8080` — somente no Compose, porta publicada na máquina            |
| `PORT`                | `8080`                                                             |
| `JWT_SECRET`          | Segredo de demonstração declarado no YAML, mínimo de 32 caracteres |
| `JWT_ACCESS_TTL`      | `15m`                                                              |
| `JWT_REFRESH_TTL`     | `2h`                                                               |
| `DEMO_ADMIN_EMAIL`    | `admin@exemplo.com`                                                |
| `DEMO_ADMIN_PASSWORD` | `Admin@123`                                                        |

## Onde explicar o código

Todos os pacotes ficam em `src/main/java/br/com/exemplo/securityapi`:

- `security/SecurityConfig.java`: rotas públicas, modo stateless, filtro e hierarquia aplicada ao `@PreAuthorize`.
- `security/FiltroTokenAcesso.java`: autenticação de cada chamada protegida.
- `autenticacao/TokenService.java`: emissão, finalidade e validação dos tokens.
- `autenticacao/AutenticacaoController.java`: login e renovação.
- `usuario/UsuarioService.java`: `UserDetailsService`, cadastro e BCrypt.
- `produto/ProdutoController.java`: autorização declarativa em uma API concreta.
- `erro/TratadorErros.java`: respostas de erro em formato Problem Detail.
