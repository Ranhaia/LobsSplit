# DESIGN SYSTEM — LobsSplit (Port Jetpack Compose do R.DS)

> **Origem Visual:** Port fiel dos tokens do Design System **`R.DS`** para **Android Nativo (Kotlin + Jetpack Compose + Material 3)**.  
> **Direção Visual:** Utilitário-Editorial de Alta Clareza (*"Clareza Financeira Sem Ruído"*).  
> **Regra Anti-AI-Slop:** Sem cards aninhados em cascata, sem degradês genéricos decorativos, sem sombras pesadas. Hierarquia via **superfícies tonais do `R.DS`**, **bordas finas `1.dp` (`--border-width`)**, **números tabulares (`tnum`)** e **cor semântica apenas para estado financeiro**.

---

## 1. Paleta de Cores e Tokens (`R.DS` -> `LobsColors.kt`)

Todos os tokens abaixo mapeiam diretamente os tokens do **`R.DS`** (tema padrão `:root` e `.dark` + escalas primitivas globais de status e categóricas de `globals.css`):

```kotlin
package com.lobslab.lobssplit.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object RdsShapes {
    val RadiusBase = 10.dp          // --radius: 0.625rem (10px)
    val RadiusSm = 6.dp             // calc(--radius - 4px)
    val RadiusMd = 8.dp             // calc(--radius - 2px)
    val RadiusLg = 10.dp            // --radius
    val RadiusXl = 14.dp            // calc(--radius + 4px)
    val Radius2x = 20.dp            // calc(--radius * 2)
    val BorderWidth = 1.dp          // --border-width: 1px
}

object RdsMotion {
    const val DurationFastMs = 150  // --motion-duration-fast
    const val DurationBaseMs = 200  // --motion-duration-base
    const val DurationSlowMs = 350  // --motion-duration-slow
    const val ScalePressed = 0.98f  // --scale-pressed
}

object LobsColors {
    // --- Superfícies & Neutros (Light — :root do R.DS) ---
    val LightBackground = Color(0xFFF5F3F1)        // --background
    val LightForeground = Color(0xFF1C1B19)        // --foreground
    val LightCard = Color(0xFFFFFFFF)              // --card
    val LightCardForeground = Color(0xFF1C1B19)    // --card-foreground
    val LightPrimary = Color(0xFF171717)           // --primary
    val LightPrimaryForeground = Color(0xFFFFFFFF) // --primary-foreground
    val LightSecondary = Color(0xFFE2E2E2)         // --secondary
    val LightSecondaryForeground = Color(0xFF1B1B1B)
    val LightMuted = Color(0xFFEFEEEB)             // --muted
    val LightMutedForeground = Color(0xFF494741)   // --muted-foreground
    val LightBorder = Color(0xFFC9C6BF)            // --border
    val LightInput = Color(0xFF797771)             // --input
    val LightRing = Color(0xFF5E5E5E)              // --ring

    // --- Superfícies & Neutros (Dark — .dark do R.DS) ---
    val DarkBackground = Color(0xFF141311)         // --background
    val DarkForeground = Color(0xFFE3E2DF)         // --foreground
    val DarkCard = Color(0xFF201F1D)               // --card
    val DarkCardForeground = Color(0xFFE3E2DF)     // --card-foreground
    val DarkPrimary = Color(0xFFE2E2E2)            // --primary
    val DarkPrimaryForeground = Color(0xFF1B1B1B)  // --primary-foreground
    val DarkSecondary = Color(0xFF474747)          // --secondary
    val DarkSecondaryForeground = Color(0xFFE2E2E2)
    val DarkMuted = Color(0xFF2B2A28)              // --muted
    val DarkMutedForeground = Color(0xFFC9C6BF)    // --muted-foreground
    val DarkBorder = Color(0xFF494741)             // --border
    val DarkInput = Color(0xFF93908A)              // --input
    val DarkRing = Color(0xFFC6C6C6)               // --ring

    // --- Semântica Financeira (Primitivos globais do R.DS) ---
    // Positivo / Entradas / Boleto Pago / Melhor Cartão Hoje
    val SuccessLight = Color(0xFF007A11)           // --color-success-700 (contraste AA)
    val SuccessDark = Color(0xFF83D186)            // --color-success-400
    val SuccessContainerLight = Color(0xFFEDF9ED)  // --color-success-100
    val SuccessContainerDark = Color(0xFF003C00)   // --color-success-900

    // Alerta / Vencendo Hoje / Cartão Fecha em <= 3 dias
    val WarningLight = Color(0xFF8F5500)           // --color-warning-700
    val WarningDark = Color(0xFFE1B34D)            // --color-warning-400
    val WarningContainerLight = Color(0xFFFBF4E6)  // --color-warning-100
    val WarningContainerDark = Color(0xFF492400)   // --color-warning-900

    // Perigo / Atrasado / Saldo Projetado Negativo (--destructive + danger scale)
    val DangerLight = Color(0xFFB91B25)            // --destructive (Light)
    val DangerDark = Color(0xFFC82E32)             // --destructive (Dark)
    val DangerTextDark = Color(0xFFFF998C)         // --color-danger-400 (texto sobre fundo escuro)
    val DangerContainerLight = Color(0xFFFFF0EE)   // --color-danger-100
    val DangerContainerDark = Color(0xFF5C0205)    // --color-danger-900

    // Cartões de Crédito / Info (--color-info-* do R.DS)
    val CreditLight = Color(0xFF305AC2)            // --color-info-700
    val CreditDark = Color(0xFF90B9FF)             // --color-info-400
    val CreditContainerLight = Color(0xFFEEF5FF)   // --color-info-100
    val CreditContainerDark = Color(0xFF0D2769)    // --color-info-900

    // Tokens de IA / Sugestões Gemini (--ai-* do R.DS)
    val AiSurfaceLight = Color(0xFFF9F9FF)         // --ai-surface
    val AiTextLowLight = Color(0xFF47359C)         // --ai-text-low
    val AiTextHighLight = Color(0xFF20005F)        // --ai-text-high
    val AiSurfaceDark = Color(0xFF20005F)          // --ai-surface (.dark)
    val AiTextLowDark = Color(0xFFC2C1FF)          // --ai-text-low (.dark)
    val AiTextHighDark = Color(0xFFEFEFFF)         // --ai-text-high (.dark)

    // Paleta Categórica para Gráficos (--color-categorical-1..10 do R.DS)
    val CategoricalCharts = listOf(
        Color(0xFF007CC1), // categorical-7 (Azul)
        Color(0xFF008D57), // categorical-5 (Esmeralda)
        Color(0xFFB45100), // categorical-2 (Laranja)
        Color(0xFF8C52B8), // categorical-9 (Violeta)
        Color(0xFFBD4049), // categorical-1 (Carmim)
        Color(0xFF008A96), // categorical-6 (Teal)
        Color(0xFF936B00), // categorical-3 (Ocre)
        Color(0xFF5366CE)  // categorical-8 (Índigo)
    )
}
```

---

## 2. Tipografia, Iconografia e Alinhamento Numérico

Seguindo a especificação tipográfica do **`R.DS`**:
- **Fonte principal (`--font-sans` e `--font-heading`):** `Inter` (carregada via Google Fonts / `res/font` no Android, com fallback `FontFamily.SansSerif`).
- **Iconografia (`--icon-font-family`):** **Material Symbols Rounded** (`24.dp` optical size, stroke weight 400, sem preenchimento excessivo).
- **Regra obrigatória para dinheiro:** Todo `Text` com valor monetário ou data tabular **deve** aplicar `fontFeatureSettings = "tnum"`.

| Token | Uso | Tamanho / Peso |
| :--- | :--- | :--- |
| `DisplayBalance` | Saldo Real Hoje (Card Principal) | `32.sp` / `Bold` (`tnum`) |
| `HeadlineSection` | Títulos de tela e Saldo Projetado | `20.sp` / `SemiBold` (`tnum`) |
| `TitleCard` | Nome de conta, cartão, meta ou seção | `16.sp` / `SemiBold` |
| `BodyItem` | Descrição de boleto, transação ou tag | `15.sp` / `Medium` |
| `AmountRow` | Valor na linha do cronograma/lista | `15.sp` / `SemiBold` (`tnum`) |
| `CaptionMeta` | Data, instituição, autor, status | `12.sp` / `Normal` |

---

## 3. Navegação e Telas (Bottom Bar + FAB)

Mantemos **4 abas principais** na `NavigationBar` + **1 FAB (`+`)** para Lançamento Rápido (e acesso rápido a Busca e Metas):

1. **Cronograma (Home):**
   - Topo: Card de **Saldo Real Hoje** vs. **Saldo Projetado no Mês** + botão de privacidade (olhinho) + pílula **"Melhor Cartão Hoje"**.
   - Gráfico compacto expansível: **Curva de Saldo Projetado do Mês**.
   - Linha do tempo agrupada por dia (Entradas, Boletos, Vencimento de Faturas e Saldo Acumulado do Dia).
2. **Boletos:**
   - Filtros (`Pendentes`, `Vencendo/Atrasados`, `Pagos`), busca por texto/tag, código de barras com cópia em 1 toque, anexo (foto/PDF) e botão **Marcar como Pago**.
3. **Cartões:**
   - Card destaque **"Melhor Cartão Hoje"** (algoritmo fechamento/vencimento).
   - Gráfico **Projeção de Faturas (Próximos 3–6 meses)**.
   - Lista de cartões com semáforo de fechamento e limite disponível.
4. **Análises & Contas** *(ou Contas + Análises/Metas)*:
   - Gráfico **Gastos por Tag / Categoria** (barras horizontais comparando mês atual vs. anterior).
   - **Metas / Reservas do Casal** (separadas do Saldo Real gastável).
   - **Contas Bancárias** dos dois cônjuges + status **Open Finance (Meu Pluggy CPF 1 / CPF 2)** + Busca global.

---

## 4. Gráficos & Visualização (Vico / Canvas Compose)

Para evitar gráficos poluídos no mobile, o app adota **Vico** (biblioteca nativa Jetpack Compose) ou `Canvas` leve seguindo a paleta `LobsColors.CategoricalCharts` e `RdsShapes`:

1. **Curva de Saldo Projetado (Mês):**
   - Gráfico de linha/área limpa (eixo X = dias do mês `1..30/31`; eixo Y = saldo em `R$` oculto/simplificado com tooltip ao tocar).
   - Linha de referência tracejada em `R$ 0,00`; trechos abaixo de zero pintados em `DangerLight`/`DangerTextDark` para alertar dias de aperto antes que aconteçam.
2. **Projeção de Faturas (Próximos 3–6 meses):**
   - Barras verticais empilhadas ou agrupadas por cartão/mês mostrando parcelas já comprometidas.
   - Toque em um mês abre a lista das parcelas daquele ciclo.
3. **Gastos por Tag / Categoria:**
   - **Barras horizontais ordenadas** (do maior gasto para o menor — sempre mais legível no celular que gráfico de pizza/rosca), mostrando valor em `R$` (`tnum`) e marcador discreto da média/mês anterior.

---

## 5. Widget Android (Jetpack Glance — Tela Inicial)

Widget `2x2` ou `4x2` seguindo as cores do `R.DS` (`LightCard`/`DarkCard`, borda `1.dp`, raio `16.dp`):
- **Linha 1:** `Saldo Real Hoje` (com botão de atualizar / ocultar)
- **Linha 2:** `Próximo Boleto:` título + data + valor (ex.: *Energia • Amanhã • R$ 240,00*)
- **Linha 3 (pílula):** `Melhor Cartão Hoje:` *C6 Black (••1234) — 38d*
- **Ação rápida:** Ícone `+` no canto do widget abre direto o Bottom Sheet de **Lançamento Rápido**.

---

## 6. Componentes-Chave e Microinterações (`R.DS`)

- **Cards e Superfícies:** Fundo `LightCard`/`DarkCard`, borda `RdsShapes.BorderWidth` (`1.dp`) em `LightBorder`/`DarkBorder`, `RoundedCornerShape(RdsShapes.RadiusLg)` (`10.dp`) ou `RadiusXl` (`14.dp` para cards de destaque). Sem elevação sombreada pesada.
- **Feedback de toque (`ScalePressed`):** Botões principais e chips de seleção rápida usam animação de escala `0.98f` com `150ms` (`RdsMotion.DurationFastMs`).
- **Alvos de toque:** Mínimo `48.dp x 48.dp` e contraste mínimo WCAG AA (`4.5:1`, preservando a regra do `R.DS` de contraste em tema claro e escuro).
- **Bottom Sheet de Lançamento Rápido:** Abertura direta no teclado numérico do valor, seletor `Despesa | Crédito | Boleto | Receita`, chips de conta/cartão, anexo opcional e tags livres.
