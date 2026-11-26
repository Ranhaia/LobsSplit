package com.lobslab.lobssplit.domain.parser

import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.PaymentMethod
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FiscalReceiptParserTest {

    @Test
    fun `parseQrCode parses SAT-SP pipe payload accurately`() {
        val satQr = "35261147508411000156590001234560000123456789|20261125173000|148.90||assinaturaBase64=="
        val draft = FiscalReceiptParser.parseQrCode(satQr)

        assertEquals(ReceiptSourceType.SAT, draft.sourceType)
        assertEquals("35261147508411000156590001234560000123456789", draft.accessKey)
        assertEquals("47.508.411/0001-56", draft.merchantCnpj)
        assertEquals(LocalDate.of(2026, 11, 25), draft.issueDate)
        assertEquals(14890L, draft.totalCents)
        assertNull(draft.consultationUrl)
    }

    @Test
    fun `parseQrCode parses NFC-e v2 URL with consultation link and key`() {
        val nfceUrl = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261111222333000144650010000012341000012345|2|1|1|AABBCCDDEE"
        val draft = FiscalReceiptParser.parseQrCode(nfceUrl)

        assertEquals(ReceiptSourceType.NFCE, draft.sourceType)
        assertEquals("35261111222333000144650010000012341000012345", draft.accessKey)
        assertEquals("11.222.333/0001-44", draft.merchantCnpj)
        assertEquals(nfceUrl, draft.consultationUrl)
    }

    @Test
    fun `parseSefazHtml extracts merchant, date, total and line items`() {
        val sampleHtml = """
            <html>
              <body>
                <div class="txtTopo" id="u20">SUPERMERCADO ZONA SUL LTDA</div>
                <div>CNPJ: 11.222.333/0001-44</div>
                <div id="infos">Emissão: 25/11/2026 18:12:00</div>
                <table id="tabResult">
                  <tr>
                    <td>
                      <span class="txtTit">BANANA PRATA KG</span>
                      <span class="Rqtd"><strong>Qtde.:</strong>1,5</span>
                    </td>
                    <td>
                      <span class="valor">14,90</span>
                    </td>
                  </tr>
                  <tr>
                    <td>
                      <span class="txtTit">CAFE PILAO 500G</span>
                      <span class="Rqtd"><strong>Qtde.:</strong>2</span>
                    </td>
                    <td>
                      <span class="valor">37,80</span>
                    </td>
                  </tr>
                </table>
                <div id="linhaTotal">
                  <span class="totalNumb txtMax">52,70</span>
                </div>
              </body>
            </html>
        """.trimIndent()

        val base = ParsedReceiptDraft(
            accessKey = "35261111222333000144650010000012341000012345",
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://example.com"
        )
        val parsed = FiscalReceiptParser.parseSefazHtml(sampleHtml, base)

        assertEquals("SUPERMERCADO ZONA SUL LTDA", parsed.merchantName)
        assertEquals("11.222.333/0001-44", parsed.merchantCnpj)
        assertEquals(LocalDate.of(2026, 11, 25), parsed.issueDate)
        assertEquals(5270L, parsed.totalCents)
        assertEquals(2, parsed.items.size)
        assertEquals("BANANA PRATA KG", parsed.items[0].name)
        assertEquals("1,5", parsed.items[0].quantityText)
        assertEquals(1490L, parsed.items[0].totalCents)
        assertEquals("CAFE PILAO 500G", parsed.items[1].name)
        assertEquals(3780L, parsed.items[1].totalCents)
        assertNull(parsed.enrichmentNote)
    }

    @Test
    fun `parseSefazHtml stops cleanly on CAPTCHA detection`() {
        val captchaHtml = """
            <html>
              <body>
                <form><div class="g-recaptcha" data-sitekey="xyz"></div></form>
              </body>
            </html>
        """.trimIndent()

        val base = ParsedReceiptDraft(
            accessKey = "35261111222333000144650010000012341000012345",
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://example.com",
            totalCents = 5270L
        )
        val parsed = FiscalReceiptParser.parseSefazHtml(captchaHtml, base)

        assertNotNull(parsed.enrichmentNote)
        assertTrue(parsed.enrichmentNote!!.contains("verificação humana"))
        assertTrue(parsed.items.isEmpty())
    }

    @Test
    fun `findMatchingTransactions ranks closest amount and date within window`() {
        val draft = ParsedReceiptDraft(
            issueDate = LocalDate.of(2026, 11, 25),
            totalCents = 14890L
        )
        val transactions = listOf(
            Transaction(
                id = "tx_far",
                title = "Compra antiga",
                direction = MoneyDirection.EXPENSE,
                paymentMethod = PaymentMethod.CREDIT_CARD,
                amountCents = 14890L,
                date = LocalDate.of(2026, 11, 10)
            ),
            Transaction(
                id = "tx_exact",
                title = "Pão de Açúcar",
                direction = MoneyDirection.EXPENSE,
                paymentMethod = PaymentMethod.CREDIT_CARD,
                amountCents = 14890L,
                date = LocalDate.of(2026, 11, 25)
            ),
            Transaction(
                id = "tx_close",
                title = "Outro mercado",
                direction = MoneyDirection.EXPENSE,
                paymentMethod = PaymentMethod.DEBIT_PIX,
                amountCents = 14950L,
                date = LocalDate.of(2026, 11, 26)
            ),
            Transaction(
                id = "tx_income",
                title = "Pix recebido",
                direction = MoneyDirection.INCOME,
                paymentMethod = PaymentMethod.DEBIT_PIX,
                amountCents = 14890L,
                date = LocalDate.of(2026, 11, 25)
            )
        )

        val matches = FiscalReceiptParser.findMatchingTransactions(draft, transactions)
        assertEquals(2, matches.size)
        assertEquals("tx_exact", matches[0].id)
        assertEquals("tx_close", matches[1].id)
    }
}
