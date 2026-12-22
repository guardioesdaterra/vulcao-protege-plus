# Ameaças: o que tenta enganar quem a gente ama

Guia em linguagem simples sobre os golpes e abusos mais comuns contra
pessoas idosas no Android — e como o VULCÃO PROTEGE+ ajuda em cada caso.
Para ler junto com a avó, o avô, a mãe, o pai. Sem assustar: informar.

## 1. Notificações falsas do Chrome (e de outros navegadores)

**Como é:** aparece uma notificação dizendo "Seu celular está infectado!",
"5 vírus detectados", "Sua memória está cheia, limpe agora" ou
"Você ganhou um prêmio". Ao tocar, abre um site que pede para instalar um
"antivírus", assinar algo caro ou informar dados do cartão.

**Por que acontece:** algum site pediu permissão para enviar notificações
("Permitir notificações?") e a pessoa tocou em Permitir sem perceber.
A partir daí o site manda notificação como se fosse o sistema.

**Como o app ajuda:** o monitor de notificações reconhece os textos
clássicos ("celular infectado", "você ganhou", "clique aqui" + urgência),
soma os sinais, percebe que veio do navegador e mostra alerta próprio:
*"Cuidado: isto pode ser golpe. Não clique."*

**O que fazer na hora:**

1. Não tocar na notificação suspeita.
2. Abrir o Chrome → ⋮ → Configurações → Configurações do site →
   Notificações → bloquear/remover sites desconhecidos.
3. Combinar a regra de ouro: **site nenhum sabe se seu celular tem vírus.**

## 2. Golpes que imitam banco, Correios, INSS e governo

**Como é:** notificação ou mensagem com "conta bloqueada, regularize
agora", "encomenda retida, pague a taxa", "benefício suspenso, faça a
prova de vida pelo link", "Pix pendente, confirme aqui".

**Sinais:** pressa ("urgente", "última chance"), pedido de senha ou de
código de verificação, link encurtado (bit.ly e afins), endereço estranho.

**Regras de ouro:**

- Banco **nunca** pede senha nem código por notificação, ligação ou mensagem.
- Correios não cobra taxa por link de notificação para liberar encomenda.
- INSS/governo não suspende benefício por link; confira no app oficial
  (Meu INSS, gov.br) ou pessoalmente.
- Na dúvida, **feche tudo e abra o aplicativo oficial** digitando você
  mesmo, ou ligue para o número atrás do cartão.

**Como o app ajuda:** regras em português pontuam esses padrões e alertam
antes do clique. Ele não apaga a notificação original — a evidência fica
para um familiar olhar depois.

## 3. Aplicativos cheios de anúncios

**Como é:** joguinho, "limpador de celular", lanterna, conversor ou
"antivírus grátis" que mostra anúncio em tela cheia a cada toque, manda
notificação de propaganda o dia todo e deixa o celular lento. Alguns
instalam outros aplicativos ou cobram assinatura escondida.

**Como o app ajuda:**

- a VPN local bloqueia os domínios das redes de anúncios mais comuns,
  reduzindo anúncio em apps e navegadores;
- o monitor conta notificações por aplicativo: passou de 20, alerta que
  aquilo é anúncio disfarçado e mostra a pontuação de risco;
- a pontuação sobe com permissões perigosas e origem duvidosa.

**Limite honesto:** anúncio servido do mesmo domínio do conteúdo
(YouTube, redes sociais) não é separável por DNS sem root. E app que usa
DNS criptografado próprio (DoH) pode escapar do filtro.

**O que fazer:** desinstalar o que não se usa, preferir aplicativos
conhecidos, desconfiar de "grátis" que pede permissão demais.

## 4. Instalação de fora da Play Store (sideload)

**Como é:** link no WhatsApp/SMS ("atualize seu banco por aqui",
"novo app do governo") leva a baixar um APK e instalar por fora da loja.
É o caminho clássico de trojan bancário no Brasil: o app falso rouba
senha, lê SMS de código e, com acessibilidade, opera a conta sozinho.

**Como o app ajuda:** ao instalar qualquer aplicativo novo, ele verifica
de onde veio e quais permissões perigosas pede (ler SMS, acessibilidade,
aparecer por cima de outros apps, instalar outros apps…). Se a origem
não for a loja oficial ou o risco for alto, alerta na hora:
*"Se não foi você que instalou, não abra e peça ajuda a um familiar."*

**Limite honesto:** o aviso é depois da instalação; um app comum não pode
impedir a instalação de outro. O Play Protect continua sendo importante:
mantenha-o ligado.

**O que fazer:**

1. Nunca instalar aplicativo por link recebido.
2. Banco, governo e operadora: só pela Play Store, conferindo o nome do
   desenvolvedor.
3. Se instalou algo estranho: não abrir, ligar para um familiar, e se
   houver suspeita de roubo, ligar para o banco por outro telefone.

## 5. Permissões perigosas — o que cada uma significa

| Permissão | Em português claro | Por que preocupa |
|---|---|---|
| Acessibilidade | "controlar a tela por você" | Pode ler tudo e tocar por você, inclusive no banco |
| Ler/receber SMS | "ler suas mensagens" | Rouba código de verificação |
| Aparecer por cima de apps | "janela flutuante" | Mostra tela falsa de login sobre o app do banco |
| Instalar outros apps | "baixar e instalar sozinho" | Instala o golpe de verdade depois |
| Ler notificações | "ler todos os avisos" | Vê código, saldo, conversa (só dê a quem você confia — inclusive este app) |
| Contatos/localização/câmera/áudio | — | Privacidade e chantagem |

## 6. Combinados de família que valem mais que qualquer app

1. **Palavra-código da família** para pedidos de dinheiro por mensagem
   ("mãe, troquei de número, faz um Pix") — golpe do falso filho.
2. **Alerta vermelho = parar e chamar alguém.** Sem vergonha de perguntar.
3. Revisar juntos, uma vez por mês: aplicativos instalados, notificações
   permitidas no Chrome, assinaturas na Play Store.
4. Deixar na tela inicial só o essencial, com fonte grande.
5. Ninguém do banco liga pedindo senha, código ou para "transferir para
   uma conta segura". **Desligue e ligue você para o banco.**

---

*VULCÃO PROTEGE+ é uma camada de ajuda, não uma garantia. Tecnologia
protege um pouco; conversa protege muito.*
