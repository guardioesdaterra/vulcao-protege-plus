# Arquitetura do VULCÃO PROTEGE+

Visão técnica curta para quem for auditar ou contribuir. Princípios:
**filtragem no aparelho, sem dependências externas no APK, fonte grande e
limites claros. O DNS permitido é encaminhado ao resolvedor configurado.**

## Peças

```
┌──────────────────────────── Android ────────────────────────────┐
│                                                                  │
│  Apps / Chrome ──DNS──▶ AdBlockVpnService (VPN local)            │
│                              │ domínio de anúncio? ─▶ NXDOMAIN   │
│                              │ domínio normal? ─────▶ 1.1.1.1    │
│                                                                  │
│  Notificações ─▶ ScamNotificationListener ─▶ AntiGolpeRules      │
│                              │ risco alto ─▶ alerta próprio      │
│                                                                  │
│  Instalação ───▶ InstallMonitorReceiver ──▶ origem + permissões  │
│                              │ risco ──────▶ alerta próprio      │
│                                                                  │
│  RiskScorer (adaptativo) ◀── sinais + feedback do usuário        │
│  RiskStore: contadores e pesos, só no aparelho                   │
│  MainActivity: tela única, fonte grande, 2 passos de ativação    │
└──────────────────────────────────────────────────────────────────┘
```

## 1. VPN local de DNS (`vpn/`)

- `AdBlockVpnService` usa `VpnService.Builder` com endereço `10.0.0.2/32`,
  DNS fictício `10.0.0.1` e **rota só para `10.0.0.1/32`**: apenas as
  consultas DNS entram no túnel; o restante do tráfego segue o caminho
  normal (menos bateria, menos quebra, nada de servidor remoto).
- Pacotes IPv4/UDP porta 53 são analisados; `DnsPacket.question` extrai o
  QNAME; `DnsFilter` compara com as listas em `assets/blocklist/`
  (sufixo: bloquear `doubleclick.net` cobre `ads.doubleclick.net`).
- Bloqueado → resposta NXDOMAIN montada localmente.
- Permitido → encaminhado via `DatagramSocket` com `protect()` (sem isso a
  consulta voltaria ao túnel) ao resolvedor público configurado
  (`UPSTREAM_DNS`, padrão 1.1.1.1) e a resposta é reembrulhada em
  IPv4/UDP com checksum de cabeçalho IP recalculado (checksum UDP 0,
  válido em IPv4).
- Bloqueios são respondidos no leitor do túnel. Consultas encaminhadas têm
  até quatro workers, fila de oito e prazo de 2,5 s para esperar na fila e para
  a resposta do resolvedor. Se falhar, o app tenta devolver SERVFAIL.
- A lista de anúncios fica ativa enquanto o filtro está ativo. A lista de
  rastreadores pode ser desligada sem reiniciar o túnel. Não há lista de sites de golpe.
- Os contadores mostram bloqueios locais, respostas normais do resolvedor
  (incluindo NXDOMAIN legítimo) e falhas. Só em memória, por sessão, sem registrar
  os domínios consultados.
- Retomar após reiniciar é uma escolha explícita, desligada por padrão. Só
  retoma se o filtro estava ligado e o consentimento do Android continuar válido.
- Limites conhecidos: o tráfego IPv6 não passa pelo filtro; DNS por TCP
  não é tratado; DNS próprio de apps pode escapar. Uma VPN por vez no Android.
  A rede pode falhar mesmo com o túnel aberto se não alcançar o resolvedor.

## 2. Monitor de notificações (`monitor/ScamNotificationListener.kt`)

- Requer ativação manual do acesso a notificações (configuração do
  sistema). Sem isso, nada é lido — por desenho.
- Título/texto são normalizados (minúsculas, sem acento) e avaliados por
  `AntiGolpeRules`: padrões pt-BR com pesos (vírus falso, prêmio, conta
  bloqueada, Pix/boleto urgente, código de verificação, Correios, INSS,
  pedido de senha, link encurtado, urgência, origem navegador).
- Pontuação ≥ 70 → alerta forte; ≥ 40 → alerta de atenção; volume de
  notificações de um mesmo app também gera alerta (anúncio disfarçado).
- O conteúdo **não é gravado nem enviado**; só contadores por pacote.

## 3. Monitor de instalação (`monitor/InstallMonitorReceiver.kt`)

- Escuta `PACKAGE_ADDED`/`PACKAGE_REPLACED`, identifica o instalador
  (`getInstallSourceInfo` no Android 11+, fallback anterior), classifica
  origem confiável (Play Store, F-Droid) x sideload x desconhecida e lista
  permissões perigosas traduzidas para linguagem simples.
- Alerta apenas quando há motivo (risco médio/alto ou origem não oficial),
  para o alerta continuar significando algo.

## 4. Pontuação adaptativa (`risk/RiskScorer.kt`)

Sinais normalizados para 0..1:

| Sinal | Normalização | Peso inicial |
|---|---|---|
| Volume de notificações/dia | log, satura em 50/dia | 0,25 |
| Notificações suspeitas | satura em 3 | 0,35 |
| Permissões perigosas | satura em 5 | 0,25 |
| Origem | oficial 0 · sideload 0,7 · desconhecida 1 | 0,15 |

Nota = média ponderada × 100. Faixas: < 30 baixo, 30–59 fique de olho,
≥ 60 alto. Cada nota vem com motivos em pt-BR — número sem explicação não
ajuda ninguém.

**Aprendizado:** ao responder "confiável"/"suspeito" na tela principal,
os pesos são ajustados por uma regra tipo perceptron:
`peso += taxa × erro × sinal`, com taxa inicial 0,10 decaindo conforme
chegam feedbacks (mínimo 0,01) e pesos limitados a [0,05; 0,80] para
nenhum sinal sumir nem dominar. Pesos e contadores persistem em
`RiskStore` (SharedPreferences), só no aparelho.

É aprendizado simples de propósito: auditável, sem modelo opaco, sem
nuvem, e suficiente para o aparelho "aprender" o que naquela família é
normal (ex.: app de oração que manda 15 notificações boas por dia) e o
que é perigo.

## 5. Interface (`MainActivity.kt`)

Sem AndroidX nem Compose: `Activity` da plataforma, layout programático,
fonte 17–34sp, botões com alvo de toque de 160px, dois passos numerados
(1: VPN, 2: notificações), estado em linguagem simples, motivos do risco
e botões de feedback. Menos dependência = menos rastreador e build mais
auditável — coerente com a proposta.

## Segurança e privacidade do próprio app

- `allowBackup=false` e exclusões para backup e transferência em Android 12+; sem analytics; sem rede própria além do
  encaminhamento DNS ao resolvedor configurado.
- Permissões mínimas (ver README); sem acessibilidade, SMS, contatos,
  localização ou `QUERY_ALL_PACKAGES`.
- Alertas nunca apagam notificações alheias nem bloqueiam instalação:
  informar e pontuar é o papel; decidir é da pessoa/família.

## Próximos passos possíveis

- Importar listas públicas maiores (StevenBlack/hosts, EasyList) com
  respeito às licenças e medição de bateria/falso positivo.
- DNS-over-TCP e IPv6 no túnel; opção de resolvedor na tela.
- Lista branca por aplicativo (banco que quebra com VPN) via
  `addDisallowedApplication`.
- Testes unitários de `AntiGolpeRules`/`RiskScorer`/`DnsPacket`
  (lógica pura, fácil de testar na JVM).
- Publicação F-Droid (build reproduzível, sem dependências proprietárias
  já ajuda) e, se fizer sentido, Play Store.
