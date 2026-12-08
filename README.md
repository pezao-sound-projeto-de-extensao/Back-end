# Executável Windows (entrega local do cliente)

Copie **só o arquivo `desktop\gerar-instalador.cmd`** para qualquer pasta de um Windows e dê dois cliques.
Não precisa dos repositórios, de git, de nada instalado nem de administrador. O script baixa o Back-end e o
Front-end da branch `development` (zip do GitHub), JDK 21, Node e WiX numa pasta temporária, gera os
arquivos e apaga tudo o que baixou, inclusive se der erro. Para usar outra branch, troque `$Branch` no
topo do arquivo.

O resultado aparece ao lado do `.cmd`. A versão sai da data e da hora (`1.AA.DDDHH`), para cada geração
atualizar a anterior:
- `StockFlow-Setup-<versao>.exe`: instalador em português (pede administrador). Pergunta a pasta de instalação
  (padrão: Program Files) e se cria os atalhos na área de trabalho e no menu Iniciar; na tela final,
  *Iniciar o StockFlow* já vem marcado. Rodar uma versão nova por cima atualiza e mantém os dados.
- `StockFlow-<versao>-portatil.zip`: a mesma coisa sem instalar. Basta extrair e abrir `StockFlow.exe`.

Quem usa não precisa de internet nem de Java: a JVM vai junto.

- **Dados:** a subpasta `dados\` da pasta de instalação guarda `dados.db` (SQLite), `arquivos\` (imagens e
  notas), `email.properties` e `logs\`. É a mesma para todos os usuários do Windows (o instalador libera
  escrita nela), então todos veem o mesmo estoque. Ao desinstalar, o StockFlow pergunta se mantém ou
  apaga essa pasta; atualizar nunca apaga. Backup = copiar essa pasta com o sistema fechado.
- **Primeiro acesso:** `admin@stockflow.local` / `stockflow`. O banco começa vazio, só com as
  permissões e o cargo Administrador.
- **Uso:** o sistema abre no Edge em modo janela. O ícone na bandeja tem *Abrir StockFlow*,
  *Configurar e-mail...* e *Sair*.
- **E-mail remetente** (recuperação de senha): *Configurar e-mail...* pede servidor SMTP, porta, usuário,
  senha e remetente, testa a conexão e reinicia o sistema. No Gmail, use uma
  [senha de app](https://myaccount.google.com/apppasswords).
- **Celular:** no mesmo Wi-Fi, abra `http://stockflow.local:8081` (o StockFlow anuncia esse nome na rede
  por mDNS; Windows 10/11, iPhone e Android recente reconhecem). Se não abrir, use o IP que aparece em
  *Acessar pelo celular...* no ícone da bandeja (ex.: `http://192.168.0.10:8081`). O instalador libera o `StockFlow.exe` no Firewall do Windows
  só para a rede local; na versão portátil, aceite o aviso do firewall na primeira vez. Troque a senha
  do admin padrão, pois agora a rede enxerga a tela de login.
- **Porta:** 8081. Se estiver ocupada, adicione `java-options=-Dserver.port=9090` em
  `app\StockFlow.cfg` na pasta de instalação.

Por trás: profile Maven `desktop` (SQLite e entrada `StockFlowDesktop`) e profiles Spring `cliente,desktop`
(`application-desktop.properties`). O build normal e o Docker não mudam.

---

# Swagger Pela Infraestrutura

Em dev, acesse `http://localhost:8080/api/swagger-ui.html`. Em producao, use
`http(s)://<host-publico>/api/swagger-ui.html`. Os proxies encaminham apenas
`/api` para o backend; `/swagger-ui.html` sem esse prefixo vai ao frontend.

A configuracao e a especificacao ficam em `/api/v3/api-docs/swagger-config` e
`/api/v3/api-docs`. As chamadas usam a mesma origem da pagina, sem hostname
interno de container ou endereco fixo de dev/prod.

Ao abrir o Swagger, a interface consulta `/api/auth/me` e, se receber 401,
envia `POST /api/auth/refresh` usando o cookie da sessao. Antes de executar
rotas protegidas, repete essa verificacao e compartilha a renovacao entre
chamadas simultaneas. O navegador aplica os novos cookies automaticamente.

Sem uma sessao valida, execute `POST /api/auth/login` pelo proprio Swagger
ou entre no frontend no mesmo host. Depois disso, nao e necessario copiar
tokens. Os tokens permanecem nos cookies HttpOnly, nao em variaveis de
ambiente ou no localStorage; nenhuma credencial de usuario e embutida na UI.

Depois de atualizar o backend, reconstrua/reimplante sua imagem. No dev:

```powershell
docker compose -f ../DevOps/dev/docker-compose.yml up -d --build app
```

Se ocorrer erro de carga, confira no Network do navegador os dois endpoints
de documentacao acima. HTML em vez de JSON indica roteamento para o frontend;
404 pode indicar uma imagem antiga ou caminho errado; 5xx exige conferir os
logs do backend. O teste de regressao pode ser executado com:

```powershell
./mvnw.cmd -Dtest=SwaggerConfigTest test
```

---

# Padrão de Commits e Fluxo de Desenvolvimento

Este documento define o padrão de commits e o fluxo de trabalho do projeto.
O objetivo é manter o código organizado, padronizado e fácil de entender por qualquer pessoa do time.

---

# 🧱 Padrão de Commits (Conventional Commits)

Os commits seguem um padrão semântico, ou seja, cada mensagem indica claramente o que foi feito.

## Tipos de commit

* `feat` → Adiciona uma nova funcionalidade
* `fix` → Corrige um bug
* `docs` → Alterações na documentação
* `test` → Alterações/criação de testes
* `build` → Mudanças em build ou dependências
* `perf` → Melhorias de performance
* `style` → Formatação de código (lint, espaçamento, etc)
* `refactor` → Refatoração sem alterar comportamento
* `chore` → Configurações e tarefas gerais
* `ci` → Integração contínua
* `raw` → Arquivos de configuração/dados
* `cleanup` → Limpeza de código desnecessário
* `remove` → Remoção de código ou arquivos

## Exemplos

```bash
feat: adiciona logo na tela inicial
fix: corrige erro ao salvar usuário
docs: atualiza README
```

---

# 🌱 Fluxo de Desenvolvimento com Branches

## Conceito

Neste projeto, nunca trabalhamos diretamente na branch `development`.
Toda alteração deve ser feita em uma branch separada.

Isso permite:

* Trabalhar em paralelo com outras pessoas
* Evitar conflitos
* Garantir revisão de código antes de integrar

---

## 🪜 Passo a passo

### 1. Criar uma nova branch

Sempre comece garantindo que sua `development` está atualizada:

```bash
git checkout development
git pull origin development
git checkout -b feat/nome-da-feature
```

Exemplos de nome:

```bash
feat/adiciona-logo
fix/corrige-login
```

---

### 2. Desenvolver

Faça suas alterações normalmente e commit seguindo o padrão:

```bash
git add .
git commit -m "feat: adiciona logo na tela inicial"
```

---

### 3. Atualizar sua branch

Antes de subir sua branch, sincronize com a `development`:

```bash
git add .
git stash
git pull origin development
git stash apply
```

---

### 4. Subir a branch

```bash
git add .
git commit -m "feat: ajustes finais"
git push origin feat/nome-da-feature
```

---

### 5. Abrir Pull Request (PR)

No GitHub:

* Acesse o repositório
* Clique em **"Compare & pull request"**
* Configure:

  * Base: `development`
  * Compare: sua branch
* Crie o PR

---

### 6. Code Review

* Adicione 2 revisores
* Aguarde aprovação
* Faça ajustes se necessário

---

### 7. Merge

Após aprovação:

* O PR será mergeado na `development`
* Sua branch pode ser removida

---

## ⚠️ Boas práticas

* Nunca commitar direto na `development`
* Usar nomes claros nas branches
* Fazer commits pequenos e objetivos
* Sempre seguir o padrão de commit
* Atualizar sua branch antes de abrir PR

---

## 💡 Resumo

* Cada tarefa → uma branch
* Desenvolve → commit → push
* Abre PR → revisão → merge
