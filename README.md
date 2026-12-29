# MyPortf

Portfólio de imóveis para corretores. Cada corretor tem o próprio endereço (`corretor-um.myportf.com.br`), gerencia só os próprios anúncios e pode publicá-los no Instagram, na Página do Facebook e no catálogo do WhatsApp.

- **Backend:** Java 25, Spring Boot 4.2, MySQL 8.4
- **Frontend:** Vue 3, TypeScript, Tailwind 4, shadcn-vue

## Rodar localmente

Requer JDK 25 ou mais novo, Node 22.12 ou mais novo e Docker.

```bash
cp .env.example .env          # preencha as senhas e a APP_CRYPTO_KEY
docker compose up -d          # MySQL na porta 3307
cd backend && ./mvnw spring-boot:run
cd frontend && npm install && npm run dev
```

- Painel: <http://app.localhost:5173>, com `ADMIN_EMAIL` e `ADMIN_SENHA`
- Vitrine: `http://<endereço-do-corretor>.localhost:5173`

O navegador resolve `*.localhost` sozinho. O admin cria o corretor e recebe um link de uso único para ele definir a senha.

## Testes

```bash
cd backend && ./mvnw verify   # usa Docker: MySQL real, Meta simulada
cd frontend && npm test && npm run build
```

## Configuração

Tudo fica no `.env`; veja os comentários em `.env.example`. As principais:

| Variável | Para que serve |
|---|---|
| `ANUNCIO_MAX_FOTOS` | Limite de fotos por anúncio (padrão 100) |
| `FOTO_WEBP_QUALIDADE` | Qualidade do WebP, de 0 a 1 |
| `APP_CRYPTO_KEY` | Criptografa as credenciais das redes no banco |
| `SYNC_ATRASO_EDICAO` | Espera após uma edição antes de atualizar as redes |

**Guarde uma cópia da `APP_CRYPTO_KEY` fora do servidor.** Sem ela, as credenciais do banco não podem ser lidas e todos os corretores precisam reconectar. Para trocá-la, coloque a nova na frente: `2:NOVA,1:ANTIGA`.

## Produção

```bash
docker compose --profile app up -d --build
```

A aplicação responde em `127.0.0.1:8095` e precisa de um proxy reverso com HTTPS na frente.

1. **DNS:** registro curinga `*.myportf.com.br` (e o domínio principal) apontando para o servidor.
2. **Certificado curinga:** o Let's Encrypt só o emite por validação de DNS (DNS-01), então o proxy precisa de acesso à API do seu provedor de DNS.
3. **Proxy:** repasse o `Host` original, `X-Forwarded-Proto` e `X-Forwarded-For`, e aceite corpo de pelo menos `FOTO_MAX_MB`.
4. **`.env`:**

   ```
   APP_ESQUEMA=https
   APP_BASE_DOMAIN=myportf.com.br
   APP_PORTA_PUBLICA=
   APP_PROXY=native
   APP_COOKIE_SEGURO=true
   ```

**Backup:** os volumes `mysql` e `fotos` precisam ser copiados juntos. O original enviado pelo corretor não é guardado; o WebP é a única cópia.

O limite de tentativas de login fica em memória e as fotos em disco, então rode uma única instância.

## Conectar com a Meta

1. Crie um app do tipo Empresa em <https://developers.facebook.com/apps> e adicione o Login do Facebook.
2. No painel, entre como admin em **App da Meta**, copie a URL de redirecionamento e cadastre-a no app.
3. Salve o ID e a chave secreta. Se o app usa o Login do Facebook para Empresas, informe também o ID da configuração.
4. Enquanto o app não tiver **acesso avançado**, só contas com função nele conseguem conectar. Para atender outros corretores, a Meta exige verificação da empresa e App Review das permissões listadas em `META_ESCOPOS` (`application.yml`).
5. O corretor conecta em **Integrações** e escolhe a Página e o catálogo. O Instagram precisa ser profissional e estar ligado à Página.
6. Para os itens aparecerem no WhatsApp, o corretor liga o catálogo ao número no Gerenciador do WhatsApp, uma vez.

A Meta baixa as fotos pela internet. Para testar com ela a partir do seu computador, abra um túnel HTTPS para a porta 8095 e informe o endereço em `APP_MIDIA_URL`. O login da Meta também pode exigir HTTPS na URL de redirecionamento.

### O que acontece em cada rede

| | Instagram | Página do Facebook | Catálogo do WhatsApp |
|---|---|---|---|
| Publicar | Foto ou carrossel | Post com fotos | Item (exige valor) |
| Editar | Comentário com as mudanças | Atualiza o texto | Atualiza o item |
| Vendido ou alugado | Comentário | Aviso no texto | Fora de estoque |
| Desmarcar, despublicar ou excluir | Apaga o post | Apaga o post | Remove o item |

O Marketplace do Facebook não está incluído: a Meta só dá acesso a parceiros aprovados.

## Como a sincronização funciona

A tabela `publicacao` guarda, para cada anúncio e canal, o último conteúdo enviado e quando há trabalho pendente. A cada 5 segundos, `Sincronizador` compara esse conteúdo com o anúncio atual e corrige a diferença. Falhas temporárias são repetidas com espera crescente. Se a resposta de uma publicação se perder, o post é procurado na rede antes de qualquer nova tentativa, para não duplicar.

Para incluir outra rede, implemente `CanalPublicacao` e acrescente o valor em `Canal`.
