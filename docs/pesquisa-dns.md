# Vulcão Protege+: o que aprendemos com bloqueadores DNS para Android

22 de dezembro de 2026 · Pesquisa para a versão 0.3.0

A prioridade é tornar o filtro existente mais confiável, visível e fácil de ajustar. O Protege+ continua focado em DNS local e alertas de golpe em português. Não vira firewall, VPN remota nem bloqueador de conteúdo dentro de páginas.

| Prioridade | Referências | Decisão para o Protege+ |
|---|---|---|
| 1. Mostrar o que o filtro fez | [Estatísticas no AdGuard para Android](https://adguard.com/kb/adguard-for-android/features/statistics/) e [AdGuard Home](https://github.com/AdguardTeam/AdGuardHome) distinguem o DNS do restante. AdGuard Home é um servidor, não um app Android equivalente. | Contar consultas bloqueadas, respondidas e com falha na sessão, em memória. Não guardar domínios, histórico por app ou dados de tráfego. |
| 2. Dar controle sem exigir conhecimento de rede | [DNSNet](https://github.com/t895/dnsnet) oferece filtros com VPN local. [AdAway](https://github.com/AdAway/AdAway/) usa listas hosts com VPN local ou root. | Permitir desligar a lista de rastreadores sem perder a de anúncios. Retomar após reiniciar só por escolha. Sem root, updater próprio ou permissão para listar todos os apps. |
| 3. Ampliar DNS com cuidado | [Rethink](https://github.com/celzero/rethink-app/tree/main) combina firewall, DNS criptografado e listas. A [documentação Android](https://developer.android.com/develop/connectivity/vpn) explica o limite de uma VPN ativa. | Limitar concorrência, fila e espera do DNS antes de trocar o transporte. Não adicionar captura geral de tráfego. Hoje o DNS permitido segue sem criptografia ao 1.1.1.1. |
| 4. Aumentar a lista sem atrapalhar apps essenciais | [StevenBlack/hosts](https://github.com/StevenBlack/hosts) agrega fontes. [HaGeZi](https://github.com/hagezi/dns-blocklists) oferece níveis diferentes de cobertura e inclui mais telemetria nos níveis fortes. | Não importar listas nesta versão. Antes de expandir: validar licenças e atribuição de cada fonte, testar banco, saúde e governo, medir custo e preparar exceções para falsos positivos. |
| 5. Atualizar sem reinstalar | [Assinatura de apps, Android Developers](https://developer.android.com/studio/publish/app-signing). | Manter APK de teste com checksum. Definir uma chave de produção sob controle do projeto antes de oferecer atualização estável. Não colocar uma chave no Git. |

## Limites e próximos testes

- **Túnel ligado** não garante resposta do resolvedor nem cobertura de todas as consultas. Uma consulta bloqueada não significa que um anúncio sumiu. Não há uma lista de sites de golpe; os avisos de golpe usam regras de texto nas notificações.
- DNS não distingue anúncios servidos do mesmo domínio do conteúdo. DNS próprio de apps, tráfego IPv6 e consultas DNS por TCP não recebem esta filtragem. O [relato de compatibilidade no Rethink](https://github.com/celzero/rethink-app/issues/25) ilustra por que não devemos inferir cobertura de DNS Privado a partir do ícone de VPN.
- Próximo teste de produto: Android 13 ou mais recente, Wi-Fi e dados móveis, perda de rede e reconexão, banco e apps do governo, notificações reais de outros apps com consentimento e uso de CPU/bateria antes de expandir a lista.
- Pesquisa documental, sem medir os outros apps. Nenhum código ou lista desses projetos foi copiado.
