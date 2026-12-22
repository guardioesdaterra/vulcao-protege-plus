# Testar a interface do Vulcão Protege+

Use primeiro um aparelho seu. O APK do Actions é assinado para depuração, não para distribuição pela loja. Se outra compilação usou uma chave diferente, o Android pode rejeitar a atualização. Desinstalar o APK antigo apaga suas configurações e avaliações locais.

| Teste | Resultado esperado | O que não prova |
| --- | --- | --- |
| Abrir sem filtro nem acesso aos avisos | “Proteções desligadas”; vulcão cinza sem animação | Que uma mensagem ou um app é seguro |
| Cancelar o consentimento da VPN | O filtro continua desligado | Funcionalidade do filtro |
| Permitir e ligar só o filtro | “Proteção parcial”; filtro ligado; vulcão laranja e animado se as animações do sistema estiverem ligadas | Que todos os anúncios são filtrados ou que o resolvedor responde |
| Desligar o filtro no app ou nas configurações do Android | O túnel e o respectivo indicador desligam. Se os alertas continuarem ligados, o vulcão continua laranja | Que o sistema desfez alguma configuração de outro app |
| Permitir mostrar avisos e conceder acesso às notificações | “Ligados · monitor conectado” quando o Android conectar o monitor. Com o filtro desligado, a proteção ainda é parcial | Que todas as notificações são visíveis ou detectáveis |
| Bloquear os próprios avisos do app nas configurações | O app indica avisos bloqueados, mesmo se tiver acesso às notificações | Que a análise local foi desativada. Para isso, retire também o acesso às notificações |
| Rodar “Simular um aviso de golpe” | A regra marca alto risco. Com avisos permitidos, aparece uma notificação identificada como TESTE | Recebimento de notificações de outros apps |
| Rodar “Testar a lista DNS” | O domínio de anúncio cadastrado é bloqueado e o domínio de exemplo é permitido, sem consultas de rede | Que a VPN ou a internet está funcionando |

A cobertura de apps recém-instalados é limitada pelo Android. Não faça testes com APKs de procedência duvidosa, mensagens reais de golpe ou pagamentos.
