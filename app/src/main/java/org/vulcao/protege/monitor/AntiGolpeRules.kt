package org.vulcao.protege.monitor

import java.text.Normalizer

/**
 * Regras anti-golpe em pt-BR para título/texto de notificações.
 *
 * Filosofia: idoso não precisa de um antivírus que grita por qualquer
 * coisa (isso ensina a ignorar alerta). Só pontuamos padrões clássicos de
 * golpe, somamos sinais e só alertamos forte quando vários aparecem juntos
 * ou quando um padrão é inconfundível (ex.: "celular infectado, clique").
 */
object AntiGolpeRules {

    data class Verdict(
        val score: Int,                 // 0..100
        val reasonsPtBr: List<String>,
    ) {
        val isSuspicious: Boolean get() = score >= 40
        val isHighRisk: Boolean get() = score >= 70
    }

    // (trechos normalizados sem acento, pontos, explicação simples)
    private val patterns: List<Triple<List<String>, Int, String>> = listOf(
        Triple(
            listOf("celular infectado", "aparelho infectado", "virus detectado",
                "seu celular esta com virus", "remova o virus", "limpe seu celular agora"),
            45, "Diz que o celular está com vírus — golpe clássico de notificação do navegador."
        ),
        Triple(
            listOf("voce ganhou", "parabens voce foi sorteado", "premio esperando",
                "resgate seu premio", "ganhou um iphone", "vale presente gratis"),
            40, "Promete prêmio de graça — quase sempre é golpe."
        ),
        Triple(
            listOf("conta bloqueada", "conta sera bloqueada", "acesso suspenso",
                "regularize agora", "atualize seu cadastro urgente"),
            35, "Ameaça bloquear a conta para fazer você clicar com pressa."
        ),
        Triple(
            listOf("pix pendente", "pix recusado", "boleto vencido", "fatura em atraso",
                "pague agora para nao", "transferencia aguardando"),
            30, "Fala de Pix/boleto com urgência — confira direto no app do banco, nunca pelo link."
        ),
        Triple(
            listOf("codigo de verificacao", "nao compartilhe o codigo",
                "informe o codigo", "confirme o codigo recebido"),
            35, "Pede código de verificação — banco e WhatsApp nunca pedem isso por notificação."
        ),
        Triple(
            listOf("encomenda retida", "taxa de entrega", "correios: sua encomenda",
                "objeto aguardando pagamento", "alfandega"),
            30, "Imita os Correios pedindo taxa — golpe muito comum."
        ),
        Triple(
            listOf("beneficio suspenso", "inss: ", "prova de vida urgente",
                "cadastro do bolsa familia", "auxilio bloqueado"),
            35, "Imita INSS/governo — órgão público não resolve benefício por link de notificação."
        ),
        Triple(
            listOf("clique aqui", "toque aqui para", "acesse o link", "clique e ganhe"),
            15, "Pede para clicar em link."
        ),
        Triple(
            listOf("urgente", "imediatamente", "ultima chance", "so hoje", "expira em"),
            15, "Usa pressa para você não pensar."
        ),
        Triple(
            listOf("confirme seus dados", "informe sua senha", "digite sua senha",
                "atualize sua senha pelo link"),
            40, "Pede senha/dados — nunca informe por link recebido."
        ),
    )

    private val shorteners = listOf(
        "bit.ly", "tinyurl.com", "cutt.ly", "encurtador", "shorte.st", "is.gd", "t.ly"
    )

    /** Remove acentos e baixa a caixa para comparar com os padrões. */
    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "")
    }

    fun evaluate(title: String?, text: String?, packageName: String?): Verdict {
        val haystack = normalize("${title.orEmpty()} ${text.orEmpty()}")
        if (haystack.isBlank()) return Verdict(0, emptyList())

        var score = 0
        val reasons = mutableListOf<String>()
        for ((needles, points, explanation) in patterns) {
            if (needles.any { haystack.contains(it) }) {
                score += points
                reasons += explanation
            }
        }
        if (shorteners.any { haystack.contains(it) }) {
            score += 20
            reasons += "Usa link encurtado, que esconde o endereço de verdade."
        }
        // Notificação de navegador fingindo ser sistema/banco merece atenção extra.
        val fromBrowser = packageName?.contains("chrome") == true ||
            packageName?.contains("browser") == true ||
            packageName?.contains("firefox") == true
        if (fromBrowser && score > 0) {
            score += 15
            reasons += "Veio do navegador, não do aplicativo oficial — sites podem mandar notificação falsa."
        }
        return Verdict(score.coerceIn(0, 100), reasons)
    }
}
