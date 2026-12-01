# NaPortaApp - V2

![alt text](logo.png)

- Software mobile de delivery interno para gestão/controle de pedidos dos usuários do hotel, permitindo que os hóspedes realizem a solicitação de comidas, bebidas e outros serviços através de um QRCode que identifica o quarto e, respectivamente, o usuário solicitante.

> 🚧 **Status:** Em desenvolvimento

## Estrutura do Repositório

- **API**: Armazena o código backend da aplicação;
- **MOBILE**: Armazena a interface mobile do cliente (Android);
- **WEB**: Armazena a interface web do cliente;

## Stack Ferramental

- **Backend:** Node.js, Fastify, PrismaORM v7, PostgreSQL, Redis, Docker, Zod.
- **Mobile:** Java com Kotlin (Android Studio), Retrofit, Gson, OkHttp, Glide, ZXing, Android API +24.
- **Frontend:** React.js, React-Hook-Form, React-Router, Tanstack-Query, Shadcn, RadixUI, PhosphorIcons, Axios, Date-fns, Zod, Sonner, ReCharts, React-Helmet, Tailwindcss.
- **Tooling:** TypeScript, ESLint, Prettier.

## Documentação de Negócio

## Arquitetura

- [x] API REST utilizando Node.js
- [x] Autenticação baseada em JWT
- [ ] Autenticação automática via Refresh Token (JWT)
- [x] Controle de acesso baseado em papéis (RBAC)
- [x] Persistência com PostgreSQL
- [ ] Cache e Rate Limiting com Redis (rate limit em memória, no `/sessions`)
- [x] Validação de entrada com Zod
- [x] Documentação da API com Swagger (`/docs`)

### Requisitos Funcionais (RF)

#### Hóspede (app mobile)

- [x] O hóspede deve poder identificar-se pelo QRCode do quarto (deep link `naporta://guest/{token}`)
- [ ] O hóspede deve poder identificar-se lendo o QRCode pela câmera
- [x] O hóspede deve poder visualizar o cardápio com busca, filtro por categoria e paginação
- [x] O hóspede deve poder visualizar o destaque "Top Mais Pedidos" (últimos 30 dias)
- [x] O hóspede deve poder adicionar itens ao carrinho e realizar pedidos
- [x] O hóspede não deve poder realizar um novo pedido enquanto houver um pedido em andamento
- [ ] O hóspede deve poder realizar pedidos com pagamento pelo Gateway
- [x] O hóspede deve poder acompanhar o status dos seus pedidos (lista e detalhe com linha do tempo)
- [x] O hóspede deve poder cancelar um pedido pendente
- [x] O hóspede deve poder visualizar suas informações de perfil (nome e quarto)
- [x] O hóspede deve poder visualizar o histórico de todas as suas despesas (pedidos com total)
- [ ] O hóspede deve poder visualizar despesas agrupadas por data e valor
- [ ] O hóspede deve poder visualizar a quantidade de despesas por categoria
- [ ] O hóspede deve poder visualizar a quantidade de refeições registradas (total, dia e mês)
- [ ] O hóspede deve poder visualizar o valor gasto do mês e do dia
- [ ] O hóspede deve poder filtrar seu histórico de despesas por período e por categoria
- [ ] O hóspede deve poder interagir com chatbot com IA (leitura da base de dados)

#### Equipe (funcionário/administrador)

- [x] Login da equipe com bloqueio de hóspedes (`member`)
- [x] Área administrativa com menu lateral (sidebar), logout e navegação entre telas
- [x] Cadastro de quartos
- [x] Cadastro de hóspedes com geração de QRCode
- [x] Listagem de hóspedes ativos (API)
- [x] Checkout de hóspede (API)
- [ ] Checkout de hóspede pelo app
- [x] Cadastro de itens do cardápio (API e app)
- [x] Listagem de todos os itens do cardápio, inclusive indisponíveis (API e app)
- [x] Edição de itens do cardápio pelo app
- [x] Exclusão de itens do cardápio (API, app)
- [x] Listagem de usuários com paginação e filtro por nome (API e app)
- [x] Cadastro de usuários (API e app)
- [x] Troca de cargo de usuário (API, somente admin)
- [ ] Troca de cargo de usuário pelo app
- [ ] Desabilitar usuário (campo `active` ainda não existe no banco)
- [x] Listagem de todos os pedidos (API e app, com filtro por status e paginação)
- [x] Detalhe do pedido na área admin, com dados reais (API e app)
- [x] Atualização de status de pedido (API e app)
- [x] Dashboard com totais do dia e do mês (API e app, com pendentes, preparo, entregues hoje, itens e volume semanal)
- [x] Gerenciamento de categorias (API: tabela com listar, criar, editar, ativar/desativar e excluir sem itens vinculados)
- [x] Gerenciamento de categorias pelo app (tela de Categorias)
- [ ] O administrador deve poder deletar categorias pelo app
- [x] Troca do footer na área admin

#### Permissões

- [x] Cargos: `member`, `employee` e `admin`
- [x] Hóspede (`member`) não acessa a área da equipe
- [x] Funcionário (`employee`) não cria funcionários nem administradores
- [x] Somente administrador troca cargos e exclui itens do cardápio e categorias

### Requisitos Não-Funcionais (RNF)

- [x] A senha do usuário precisa estar em formato hash (bcrypt)
- [x] Os dados da aplicação precisam estar persistidos em um banco PostgreSQL
- [x] Listas de dados paginadas com 15 itens por página (API)
- [x] O banco de dados utiliza UUID v7 para performance e identificação
- [x] O usuário da equipe é identificado por JWT entre as requisições
- [x] O hóspede é identificado pelo header `X-Guest-Token` nas rotas de pedido
- [x] Todos os usuários são identificados pelo cargo: "member", "employee" ou "admin"
- [ ] O Redis deve ser utilizado para cache e rate limiting
- [x] O sistema possui tratamento centralizado de erros (API)
- [x] O administrador não pode visualizar senhas dos usuários
- [ ] Todas as rotas precisam estar documentadas com schemas detalhados no Swagger (hoje as rotas aparecem, sem schemas)
- [ ] Os testes unitários devem ter cobertura de 70% (coverage)
- [ ] O sistema deve implementar refresh token para renovação de autenticação
- [ ] A API deve registrar logs de erros e auditoria (somente logs de erro)

### Regras de Negócio (RN)

- [x] O usuário cadastrado pela equipe não pode se cadastrar com e-mail duplicado
- [x] O administrador não pode cadastrar categorias com o mesmo nome (comparação sem diferenciar maiúsculas)
- [x] O administrador não pode excluir uma categoria com itens vinculados (desative-a)
- [ ] O token de reset de senha deve expirar em 15 minutos e só pode ser usado uma vez
- [ ] O usuário que solicitou renovação de senha não pode cadastrar a mesma senha novamente
- [x] Os usuários, por padrão, recebem o cargo (permissão) de "membro"
- [x] O usuário não pode visualizar pedidos de outros hóspedes
- [x] O administrador pode visualizar todos os usuários
- [ ] Ao deletar uma conta, todos os pedidos vinculados devem ser deletados em cascata
- [x] Itens de categorias desativadas e itens indisponíveis não aparecem no cardápio do hóspede
- [x] O preço do pedido é sempre obtido do banco, nunca do cliente
- [x] Pedidos só podem ser cancelados pelo hóspede enquanto estiverem pendentes

## Fluxograma de Desenvolvimento

![alt text](fluxograma.png)

## Estrutura do Banco de Dados

### Entidades

- [x] Users
- [x] Rooms
- [x] Guests
- [x] MenuItems
- [x] Orders
- [x] OrderItems
- [x] Categories (tabela, com `name` único e `active`)
- [ ] Payments
- [ ] RefreshTokens
- [ ] PasswordResetTokens
- [ ] AuditLogs

### Relacionamentos

- [x] Um hóspede possui um quarto e vários pedidos
- [x] Uma categoria pode possuir várias refeições
- [x] Uma refeição pertence a uma categoria
- [x] Um pedido possui vários itens

## Pendências Gerais

### Concluído

- [x] Etapa 2: endpoint `GET /menu/top` (Top Mais Pedidos, últimos 30 dias)
- [x] Etapa 3: cardápio do hóspede no padrão do Figma (categorias, busca, Top Mais Pedidos, paginação)
- [x] Etapa 4: pedidos do hóspede (lista, detalhe com linha do tempo e cancelamento), em API e app
- [x] Etapa 5-0: categorias em tabela, com CRUD na API e seed inicial (pratos, bebidas, sobremesas)
- [x] Etapa 5A: área administrativa com sidebar, dashboard e pedidos (lista, detalhe e status), em API e app

### Pendente

- [ ] Etapa 5B: cardápio admin (criar, editar, disponibilidade e exclusão) e categorias no app
- [x] Ícone do app com o logo do NAPORTA (hoje usa o ícone padrão do Android)
- [ ] Checkout de hóspede pelo app
- [ ] Troca de cargo e desabilitação de usuário pelo app
- [ ] Leitura do QRCode pela câmera
- [ ] Quantidade de refeições e valor gasto no app do hóspede
- [ ] Gateway de pagamento
- [ ] Chatbot com IA
- [ ] Refresh token
- [ ] Redis para cache e rate limiting
- [ ] Testes unitários (cobertura de 70%)
- [ ] Auditoria e logs
- [ ] Redefinição de senha
- [ ] Conexão com a API via Wi-Fi em aparelho físico

## Comandos para Iniciar o Projeto

### API

#### Desenvolvimento

- `pnpm install` — instalar dependências do projeto
- `npx prisma migrate dev` — gerar arquivos .sql a partir do schema
- `npx prisma generate` — gerar arquivos de tipagem (representação) do banco
- `pnpm run dev` — iniciar a API em modo de desenvolvimento
- `pnpm run build` — gerar o build do projeto
- `pnpm run lint` — corrigir o código com o lint
- `pnpm create-admin` — criar ou promover o usuário administrador (lê `ADMIN_EMAIL` e `ADMIN_PASSWORD` do `.env`)
- `pnpm seed:categories` — criar as categorias iniciais (pratos, bebidas, sobremesas)

#### Testes

- `pnpm test` — executar os testes uma vez
- `pnpm test:watch` — executar os testes em modo watch
- `pnpm test:coverage` — executar os testes com cobertura
- `pnpm test:ui` — abrir a interface visual dos testes

#### Banco de Dados

- `npx prisma migrate reset` — apagar e recriar o banco (apaga todos os dados, use só em desenvolvimento)

#### Qualidade de Código

- `pnpm lint:fix` — corrigir problemas de lint automaticamente
- `pnpm format` — formatar o código com Prettier

### Mobile (Android)

- Ajuste a `BASE_URL` em `RetrofitClient.kt` conforme o ambiente:
  - Emulador: `http://10.0.2.2:3331/`
  - Aparelho físico via Wi-Fi: `http://IP_DO_PC:3331/` (pendente, ver abaixo)
- [ ] Conexão com a API via Wi-Fi em aparelho físico (pendente)

## Comandos de Desenvolvimento