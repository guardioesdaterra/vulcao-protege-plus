# Guia rápido da família — proteger hoje, sem esperar o app

O VULCÃO PROTEGE+ ainda precisa da primeira compilação no Android Studio.
Enquanto isso, estes 5 minutos no celular da sua avó já cortam a maior parte
dos anúncios e das notificações de golpe. Faça com ela do lado, explicando.

## 1. DNS privado anti-anúncio (2 min) — o maior efeito

Bloqueia anúncios e rastreadores em **todos** os apps e navegadores, sem
instalar nada. É o mesmo princípio da VPN local do app.

1. **Configurações → Rede e internet → DNS privado**
   (em alguns aparelhos: Configurações → Conexões → Mais configurações de
   conexão → DNS privado)
2. Escolha **Nome do host do provedor de DNS privado**
3. Digite exatamente: `dns.adguard-dns.com`
4. Salvar. Se aparecer "Não foi possível conectar", volte para Automático
   e tente de novo no Wi-Fi de casa.

Limite honesto: anúncio do mesmo domínio do conteúdo (YouTube, redes
sociais) continua passando — igual ao app sem root.

## 2. Desligar notificações de sites no Chrome (1 min)

É daqui que vem o clássico "Seu celular está com vírus!" falso.

1. Abra o **Chrome → ⋮ → Configurações → Configurações do site → Notificações**
2. Desligue **"Os sites podem pedir para enviar notificações"**
3. Na lista abaixo, apague/bloqueie qualquer site que ela não reconheça
   (nomes estranhos, prêmio, vírus, banco que não é o dela)

## 3. Travas básicas (2 min)

- **Play Protect ligado**: Play Store → foto do perfil → Play Protect →
  engrenagem → "Verificar apps" ligado
- **Instalar apps desconhecidos**: Configurações → Apps → Acesso especial →
  Instalar apps desconhecidos → tudo em **Não permitido** (WhatsApp e
  navegador inclusos — é por aí que chega APK de golpe)
- **Atualizações automáticas**: Play Store → Configurações → Atualizar apps
  automaticamente → só no Wi-Fi

## 4. Combinado de família (o que nenhum app substitui)

- Chegou mensagem de **Pix, boleto, código, prêmio ou conta bloqueada**?
  Não clica, não responde: liga para um familiar antes.
- Banco e INSS **não** pedem senha nem código por mensagem.
- Se o VULCÃO PROTEGE+ avisar "não clique, pergunte a um familiar", é isso.

---

## Quando o app compilar: roteiro de teste (15 min)

Instale primeiro no **seu** celular, não no dela.

1. Abrir o app, seguir os 2 passos numerados (VPN local + acesso a
   notificações), confirmar a notificação permanente da VPN.
2. Abrir um site cheio de anúncios e um app gratuito com propaganda:
   conferir se os anúncios somem/diminuem.
3. Instalar um app qualquer da Play Store e conferir o aviso de origem;
   depois, se tiver um APK de teste, instalar fora da loja e conferir o
   alerta mais forte.
4. Mandar para você mesmo (outro aparelho/conta) notificações de teste com
   textos **falsos de propósito** — sem links reais — e conferir o alerta:
   - "URGENTE: sua conta será bloqueada, confirme seu Pix agora"
   - "Parabéns! Você ganhou um prêmio, clique para resgatar"
   - "Seu celular está com vírus! Limpe agora"
   - "Correios: sua encomenda foi retida, pague a taxa"
   - Uma mensagem normal de família — **não** pode gerar alerta.
5. Abrir o app do banco dela (no seu celular, sua conta): se estranhar a
   VPN, anotar — é o limite conhecido de uma VPN por vez no Android.
6. Reiniciar o celular e conferir se a proteção volta sozinha.
7. Só então instalar no celular dela, com ela vendo, e repetir o passo 4
   com ela para ela reconhecer o alerta quando for de verdade.

## Publicar como open source (quando você decidir)

Nada foi publicado. Antes de subir para o GitHub: compilar uma vez,
rodar o roteiro acima, e revisar as listas em `app/src/main/assets/blocklist/`
(hoje pequenas e auditáveis de propósito).
