# Servidor do Top do Plag Launcher

Um Cloudflare Worker com KV (grátis). Ele faz duas coisas:

1. **Top online**: mostra os jogadores que escolheram participar, mesmo de versões e aparelhos diferentes.
2. **Apelido com senha**: quando alguém põe senha num apelido offline, o servidor guarda só um hash da "prova" da senha. Em outro aparelho, quem tentar adicionar esse apelido precisa digitar a senha.

## O que o launcher envia (só com a pessoa tendo aceitado)
Apelido, tipo da conta (offline, Microsoft, TokiAuth...), segundos e dias jogados. Nunca token, e-mail ou a senha em si.
A senha vira uma "prova" (PBKDF2 feito no celular) e o servidor guarda só o SHA-256 dessa prova.

## Como publicar (pelo celular, uma vez só)
Um servidor precisa morar em algum lugar, e quem escreve o código não tem conta de hospedagem. Por isso existe **um passo seu, uma única vez**:
1. Crie uma conta grátis na Cloudflare.
2. Em **My Profile > API Tokens > Create Token** crie um token com as permissões **Workers Scripts: Edit** e **Workers KV Storage: Edit** (conta inteira).
3. No GitHub do projeto: **Settings > Secrets and variables > Actions > New repository secret** e crie `CLOUDFLARE_API_TOKEN` (o token) e `CLOUDFLARE_ACCOUNT_ID` (o ID da conta, na página inicial do painel). Se quiser poder tirar trapaceiros do Top, crie também `PLAG_TOP_ADMIN_TOKEN` (um texto longo e secreto seu).

Depois disso **é tudo automático**: o workflow "Servidor do Top: publicar" roda sozinho a cada mudança em `server/plag-top` (e no botão Run workflow), publica o Worker, cria o KV, descobre o endereço e **grava em `tokito-top.json` sozinho**. O launcher lê esse arquivo da branch `plag-r003`, então não precisa de APK novo nem de colar nada. Sem os segredos o workflow só avisa e termina sem erro.

> O workflow de publicar ainda **não foi testado numa conta de verdade** (quem escreveu não tem acesso à Cloudflare). Se der erro, o log do passo diz qual. O código do servidor foi testado localmente: `node server/plag-top/test.mjs`.

## Limites honestos
- Conta offline não tem login de verdade: o Top é palavra de honra, com travas (o tempo só sobe na velocidade do relógio; apelido com senha só aceita quem tem a prova).
- O plano grátis do KV permite ~1000 gravações por dia; por isso cada conta manda no máximo 1 relatório a cada 6 horas.
- Versões antigas do launcher que não têm este código não conseguem mandar nem ver o Top. Quem atualizar para esta versão passa a participar.
- Quem alterar o app (ele é open source) pode mandar números falsos, só que devagar. Para tirar alguém: `POST /v1/admin/remove` com `Authorization: Bearer <PLAG_TOP_ADMIN_TOKEN>` e `{"name":"Apelido"}`.

## Endereços
`GET /v1/top` · `POST /v1/report` · `GET|POST /v1/claim` · `POST /v1/verify` · `POST /v1/unclaim` · `POST /v1/admin/remove`
