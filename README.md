# API de Carros com Spring Security

API de exemplo com autenticação JWT, renovação de tokens e controle de acesso por perfil. Permite cadastrar usuários e
gerenciar carros pelo Swagger ou Postman.

Desenvolvida com **Java 25, Spring Boot 4.2.0, Spring Security 7 e H2 em memória**.

## Executar com Docker

É necessário ter Docker e Docker Compose instalados e iniciados. No Windows e macOS, pode ser usado
o [Docker Desktop](https://www.docker.com/products/docker-desktop/). No Windows, selecione containers Linux. Java, Maven
e banco de dados não precisam ser instalados separadamente.

1. Baixe ou clone o projeto e abra o terminal na pasta que contém `compose.yaml`.
2. Verifique a instalação:

   ```shell
   docker version
   docker compose version
   ```

3. Construa a imagem e inicie a aplicação:

   ```shell
   docker compose up -d --build
   ```

4. Acompanhe os logs até aparecer `Started SecurityApiApplication`:

   ```shell
   docker compose logs -f api
   ```

   `Ctrl+C` encerra a visualização dos logs; a aplicação continua rodando.

5. Acesse o [Swagger](http://localhost:8080/swagger-ui.html).

A primeira construção baixa as imagens e dependências, compila o projeto e executa os testes. As seguintes reaproveitam
o cache. Para reconstruir a imagem após alterar o código, execute novamente `docker compose up -d --build`.

Para consultar o estado e encerrar a aplicação:

```shell
docker compose ps
docker compose down
```

**Os dados não são persistidos.** Cada inicialização cria um administrador e dois carros de exemplo. Parar ou
reiniciar a aplicação descarta os usuários e carros cadastrados e restaura os dados iniciais. Não há banco externo ou
volume para configurar.

## Primeiro acesso

O administrador inicial usa estas credenciais de demonstração:

| E-mail            | Senha     | Perfil |
|-------------------|-----------|--------|
| admin@exemplo.com | Admin@123 | ADMIN  |

No Swagger:

1. Abra `POST /auth/login`, clique em **Try it out** e envie:

   ```json
   {
     "email": "admin@exemplo.com",
     "senha": "Admin@123"
   }
   ```

2. Copie o `accessToken` da resposta.
3. Clique em **Authorize**, cole apenas o token, sem o prefixo `Bearer`, e aplique as credenciais.
4. Execute `GET /carros` para consultar os carros iniciais.

A resposta do login também contém `refreshToken`, `tokenType` e `expiresIn`, que informa a validade do acesso em
segundos. Em outros clientes HTTP, envie o token no header `Authorization: Bearer <accessToken>`.

Somente ADMIN pode cadastrar outros usuários. GERENTE e VENDEDOR devem ser criados por esse administrador antes de
fazer login com esses perfis.

## Perfis e permissões

A hierarquia é **ADMIN > GERENTE > VENDEDOR**. Cada usuário tem um perfil e herda as permissões dos níveis inferiores.

| Operação                             | VENDEDOR | GERENTE | ADMIN |
|--------------------------------------|:--------:|:-------:|:-----:|
| Listar e consultar carros            |   Sim    |   Sim   |  Sim  |
| Criar, alterar e excluir carros      |    —     |   Sim   |  Sim  |
| Cadastrar usuários e atribuir perfil |    —     |    —    |  Sim  |

Os três perfis são fixos. Não há cadastro público de usuários nem CRUD de perfis.

## Usar pelo Postman

### Importar pelo aplicativo

Com o aplicativo desktop do Postman aberto, entre no workspace em que deseja testar a API. Os arquivos estão na pasta
`postman` deste projeto:

- [Coleção de requisições](postman/spring-security.postman_collection.json)
- [Ambiente local](postman/local.postman_environment.json)

1. Clique em **Import**. Em versões que exibem **Use resources or import**, abra essa opção e selecione a aba
   **Import**.
2. Arraste os dois arquivos JSON para a janela de importação ou use a opção de selecionar arquivos do computador. Se
   necessário, importe um de cada vez.
3. Confirme a importação, se solicitado, e aguarde a mensagem de conclusão.
4. Em **Collections**, confira se apareceu **Spring Security — Carros e hierarquia**.
5. Em **Environments**, confira se apareceu **Spring Security — Local**. Selecione esse ambiente no seletor de ambiente
   do Postman antes de enviar requisições.
6. Abra o ambiente e confira se `baseUrl` aponta para a API iniciada, por padrão `http://localhost:8080`. Se estiver
   usando outra porta, ajuste o valor e salve a alteração.

A coleção contém as requisições e os testes; o ambiente contém a URL e as credenciais locais. É necessário importar os
dois arquivos. Veja também
a [documentação de importação do Postman](https://learning.postman.com/docs/getting-started/importing-and-exporting/importing-data).

### Executar pelo aplicativo

Com a API iniciada e o ambiente local selecionado:

1. Em **Collections**, abra o menu de opções da coleção **Spring Security — Carros e hierarquia** e selecione **Run
   collection**. Algumas versões também exibem o botão **Run** na própria coleção.
2. No **Collection Runner**, escolha execução **Functional / Local**, se essas opções aparecerem. Mantenha todas as
   requisições selecionadas, na ordem numerada, e uma iteração.
3. Confirme o ambiente **Spring Security — Local** e inicie a execução pelo botão **Run** ou **Start run**, conforme a
   versão.
4. Confira o resumo: as requisições devem concluir sem erros de conexão e as verificações devem passar. Respostas 400,
   401, 403, 404 e 409 fazem parte dos cenários de teste e não representam falha quando são o resultado esperado.

A execução faz login, cadastra usuários com e-mails únicos, captura os tokens e verifica os resultados. Pode ser
repetida na mesma instância. Não é necessário copiar tokens manualmente ao executar a coleção inteira.

Consulte
a [documentação do Collection Runner](https://learning.postman.com/docs/tests-and-scripts/running-collections/intro-to-collection-runs)
para detalhes da interface.

Para explorar uma chamada individual, abra a requisição e clique em **Send**. As chamadas protegidas dependem do login e
dos cadastros anteriores: execute primeiro a sequência numerada necessária ou rode a coleção completa uma vez.

Os arquivos não contêm tokens emitidos. Se alterar a porta ou as credenciais iniciais, ajuste `baseUrl`, `adminEmail` e
`adminPassword` no ambiente.

### Alternativa pelo CLI

Para quem já utiliza o Postman CLI:

```shell
postman collection run postman/spring-security.postman_collection.json -e postman/local.postman_environment.json --no-report-events
```

O CLI usa os arquivos locais. Uma mensagem sobre falta de credenciais para publicar os resultados na nuvem não indica
falha das requisições; confira o resumo das verificações.

## Referência da API

O contrato interativo está no [Swagger](http://localhost:8080/swagger-ui.html) e o documento JSON
em [OpenAPI](http://localhost:8080/v3/api-docs).

| Método | Rota            | Acesso                        |
|--------|-----------------|-------------------------------|
| POST   | `/auth/login`   | Público, com e-mail e senha   |
| POST   | `/auth/refresh` | Refresh token válido no corpo |
| POST   | `/usuarios`     | ADMIN                         |
| GET    | `/carros`       | VENDEDOR e superiores         |
| GET    | `/carros/{id}`  | VENDEDOR e superiores         |
| POST   | `/carros`       | GERENTE e ADMIN               |
| PUT    | `/carros/{id}`  | GERENTE e ADMIN               |
| DELETE | `/carros/{id}`  | GERENTE e ADMIN               |

### Cadastrar usuário

Os cadastros de usuários e carros retornam `201 Created`, o corpo do recurso e o header `Location` com sua URI,
como `/usuarios/{id}` ou `/carros/{id}`.

Envie em `POST /usuarios`, autenticado como ADMIN:

```json
{
  "nome": "Matheus",
  "email": "matheus@exemplo.com",
  "senha": "Senha@123",
  "perfil": "GERENTE"
}
```

E-mails são únicos e normalizados para minúsculas. O nome aceita até 100 caracteres; o e-mail, até 254. A senha exige de
8 a 64 caracteres e até 72 bytes em UTF-8. As respostas de usuários não incluem senha nem hash.

### Cadastrar ou alterar carro

Use este formato em `POST /carros` ou `PUT /carros/{id}`:

```json
{
  "marca": "Toyota",
  "modelo": "Corolla",
  "ano": 2025,
  "valor": 120000.00,
  "condicao": "USADO"
}
```

Marca e modelo são obrigatórios e aceitam até 100 caracteres cada. O ano é obrigatório e deve estar entre 1886 e

2100. O valor deve ser positivo, com até dez dígitos inteiros e duas casas decimais. A condição é obrigatória e aceita
      `NOVO` ou `USADO`.

Os valores dos exemplos são fictícios. A API demonstra o cadastro de veículos e o controle de acesso, sem cálculo de
financiamento.

### Renovar o acesso

Envie em `POST /auth/refresh`:

```json
{
  "refreshToken": "cole-aqui-o-refresh-token"
}
```

A resposta contém um novo par de tokens. Use o novo `accessToken` nas próximas chamadas; no Swagger, substitua-o em
**Authorize**.

### Respostas de erro

| Código | Significado                                                  |
|--------|--------------------------------------------------------------|
| 400    | Dados inválidos                                              |
| 401    | Credenciais ou autenticação ausentes, inválidas ou expiradas |
| 403    | Usuário autenticado sem permissão para a operação            |
| 404    | Carro inexistente                                            |
| 409    | E-mail já cadastrado                                         |

## Configuração

O Docker Compose lê as variáveis do arquivo `.env` na raiz do projeto. Todas são opcionais e já possuem valores para
execução local. Por exemplo, para trocar somente a porta publicada:

```dotenv
API_PORT=8081
```

Depois, execute `docker compose up -d` e acesse o [Swagger na porta 8081](http://localhost:8081/swagger-ui.html). Ajuste
também o `baseUrl` do Postman para `http://localhost:8081`.

| Variável              | Padrão                          | Uso                                                         |
|-----------------------|---------------------------------|-------------------------------------------------------------|
| `API_PORT`            | `8080`                          | Porta publicada pelo Compose na máquina                     |
| `PORT`                | `8080`                          | Porta da aplicação; o Compose fixa 8080 dentro do container |
| `DEMO_ADMIN_EMAIL`    | `admin@exemplo.com`             | E-mail do administrador inicial                             |
| `DEMO_ADMIN_PASSWORD` | `Admin@123`                     | Senha do administrador inicial                              |
| `JWT_SECRET`          | Segredo de demonstração no YAML | Assinatura dos tokens; mínimo de 32 caracteres              |
| `JWT_ACCESS_TTL`      | `15m`                           | Validade do token de acesso                                 |
| `JWT_REFRESH_TTL`     | `2h`                            | Validade do refresh token                                   |

Após alterar o `.env`, execute `docker compose up -d` para aplicar a configuração. Na execução direta com Java, defina
essas variáveis no ambiente do processo; o arquivo `.env` é lido pelo Compose, não pela aplicação Java.

As credenciais e o segredo padrão destinam-se à demonstração local. Para disponibilizar uma instância na rede, configure
valores próprios. O acesso será por `http://IP-DA-MAQUINA:PORTA/swagger-ui.html`, conforme a porta publicada e as regras
da rede e do firewall.

## Limites do exemplo

As senhas são armazenadas com BCrypt. A API usa tokens JWT assinados, sem sessão HTTP nem autenticação por cookies. O
usuário e seu perfil são consultados no banco a cada requisição autenticada e na renovação.

Por padrão, o acesso vale por 15 minutos e o refresh por 2 horas. O refresh não autoriza chamadas aos recursos; o token
de acesso não pode ser usado para renovar tokens. A renovação não invalida o refresh anterior, que permanece válido até
expirar.

Não há revogação de tokens, endpoint de logout ou recuperação de senha. O banco H2 é temporário e seu console web fica
desabilitado.

## Problemas comuns

| Situação                     | Como resolver                                                                                 |
|------------------------------|-----------------------------------------------------------------------------------------------|
| Docker não conecta ao engine | Inicie o Docker e aguarde sua inicialização; no Windows, confirme o modo de containers Linux. |
| Porta 8080 ocupada           | Encerre a outra instância ou configure `API_PORT=8081` no `.env`.                             |
| Swagger ainda não abre       | Confira `docker compose logs -f api` e aguarde a mensagem de inicialização.                   |
| A API retorna 401            | Faça login novamente e confira se está enviando o `accessToken`.                              |
| A API retorna 403            | Confira se o perfil do usuário permite a operação.                                            |
| Postman não encontra a API   | Selecione o ambiente local e confira seu `baseUrl`.                                           |
| Os dados desapareceram       | O H2 é em memória; reiniciar a aplicação restaura os dados iniciais.                          |

## Desenvolvimento local

### Executar com JDK 25

Instale o JDK 25, configure `JAVA_HOME` e inclua seu diretório `bin` no `PATH`. O Maven Wrapper dispensa a instalação
separada do Maven e baixa as dependências na primeira execução.

No Windows, usando PowerShell:

```powershell
java -version
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS:

```shell
java -version
sh mvnw spring-boot:run
```

Confira se `java -version` indica a versão 25. A aplicação usa as mesmas URLs e credenciais descritas acima. `Ctrl+C`
encerra o processo.

### Testes e build

No Windows:

```powershell
.\mvnw.cmd verify
```

No Linux ou macOS:

```shell
sh mvnw verify
```

Os testes cobrem autenticação, cadastro, validações, refresh, hierarquia e controle de acesso. A expiração dos tokens é
testada com relógio controlado, sem esperas reais.

O build gera um JAR executável:

```shell
java -jar target/spring-security-api-1.0.0-SNAPSHOT.jar
```

No Windows, encerre a execução desse JAR antes de gerar outro build, pois o Java mantém o arquivo aberto. Durante o
desenvolvimento, prefira `spring-boot:run`.

### Docker sem Compose

```shell
docker build -t exemplo-spring-security:local .
docker run --rm --name security-demo -p 8080:8080 exemplo-spring-security:local
```

Os logs aparecem no terminal e `Ctrl+C` encerra a aplicação. Em outro terminal, use `docker stop security-demo`. Para
configurar variáveis, passe `-e NOME=valor` no `docker run`.

## Material de apresentação

O [guia do apresentador](GUIA-APRESENTACAO.md) reúne o roteiro da demonstração e as referências ao código.
