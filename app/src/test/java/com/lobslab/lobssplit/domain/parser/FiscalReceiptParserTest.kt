package com.lobslab.lobssplit.domain.parser

import com.lobslab.lobssplit.data.receipt.FiscalReceiptFetcher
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

    @Test
    fun `parseQrCode normalizes schemeless gov br URL and encoded pipes`() {
        val raw = "www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261111222333000144650010000012341000012345%7C2%7C1%7C1%7C89.50%7CABCDEF"
        val draft = FiscalReceiptParser.parseQrCode(raw)

        assertEquals(ReceiptSourceType.NFCE, draft.sourceType)
        assertEquals("https://$raw", draft.consultationUrl)
        assertEquals("35261111222333000144650010000012341000012345", draft.accessKey)
        assertEquals(8950L, draft.totalCents)
    }

    @Test
    fun `parseSefazHtml extracts items from Bootstrap table layout like SEFAZ-MG`() {
        val mgHtml = """
            <html>
              <body>
                <table>
                  <thead><tr><th><h4>SUPERMERCADO BH LTDA</h4></th></tr></thead>
                </table>
                <div>CNPJ: 04.641.376/0001-36</div>
                <div class="panel-body">Emissão: 26/11/2026 14:20:00</div>
                <table id="myTable" class="table">
                  <tbody>
                    <tr>
                      <td><h7>ARROZ TIPO 1 5KG</h7></td>
                      <td>Qtde total de itens: 2</td>
                      <td>UN: PCT</td>
                      <td>Valor total R$: 45,80</td>
                    </tr>
                    <tr>
                      <td><h7>LEITE INTEGRAL 1L</h7></td>
                      <td>Qtde total de itens: 3</td>
                      <td>UN: UN</td>
                      <td>Valor total R$: 17,97</td>
                    </tr>
                  </tbody>
                </table>
                <div>Valor pago R$: 63,77</div>
              </body>
            </html>
        """.trimIndent()

        val base = ParsedReceiptDraft(
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://portalsped.fazenda.mg.gov.br/portalnfce/sistema/qrcode.xhtml?p=test"
        )
        val parsed = FiscalReceiptParser.parseSefazHtml(mgHtml, base)

        assertEquals("SUPERMERCADO BH LTDA", parsed.merchantName)
        assertEquals("04.641.376/0001-36", parsed.merchantCnpj)
        assertEquals(LocalDate.of(2026, 11, 26), parsed.issueDate)
        assertEquals(6377L, parsed.totalCents)
        assertEquals(2, parsed.items.size)
        assertEquals("ARROZ TIPO 1 5KG", parsed.items[0].name)
        assertEquals("2", parsed.items[0].quantityText)
        assertEquals(4580L, parsed.items[0].totalCents)
        assertEquals("LEITE INTEGRAL 1L", parsed.items[1].name)
        assertEquals(1797L, parsed.items[1].totalCents)
        assertNull(parsed.enrichmentNote)
    }

    @Test
    fun `sanitizeConsultationUrl upgrades http and percent-encodes pipes`() {
        val raw = "http://www.fazenda.pr.gov.br/nfce/qrcode?p=41261111222333000144650010000012341000012345|2|1|1|HASH"
        val sanitized = FiscalReceiptFetcher.sanitizeConsultationUrl(raw)

        assertEquals(
            "https://www.fazenda.pr.gov.br/nfce/qrcode?p=41261111222333000144650010000012341000012345%7C2%7C1%7C1%7CHASH",
            sanitized
        )
    }

    @Test
    fun `parseSefazHtml detects SEFAZ-RJ F5 WAF IP block clearly`() {
        val blockedHtml = """
            <html><body>SECRETARIA DE ESTADO DE FAZENDA DO RIO DE JANEIRO<br/>
            nosso serviço de segurança da informação bloqueia acessos provenientes desses endereços IP.<br/>
            Número de ID é: &lt;12529654039388729746&gt;</body></html>
        """.trimIndent()

        val base = ParsedReceiptDraft(
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://consultadfe.fazenda.rj.gov.br/consultaNFCe/QRCode?p=test"
        )
        val parsed = FiscalReceiptParser.parseSefazHtml(blockedHtml, base)

        assertNotNull(parsed.enrichmentNote)
        assertTrue(parsed.enrichmentNote!!.contains("SEFAZ-RJ"))
        assertTrue(parsed.items.isEmpty())
    }

    @Test
    fun `parseSefazHtml supports JSF prefixed ids from SEFAZ-RJ`() {
        val jsfHtml = """
            <html>
              <body>
                <div id="j_idt10:u20">PREZUNIC COMERCIAL LTDA</div>
                <div>CNPJ: 33.111.222/0001-99</div>
                <div id="j_idt10:infos">Emissão: 26/11/2026 19:05:00</div>
                <table id="j_idt10:tabResult">
                  <tr>
                    <td>
                      <span class="txtTit">PAO FRANCES KG</span>
                      <span class="Rqtd">Qtde.: 0,450</span>
                    </td>
                    <td><span class="valor">7,65</span></td>
                  </tr>
                </table>
                <div id="j_idt10:linhaTotal">
                  <span class="totalNumb">7,65</span>
                </div>
              </body>
            </html>
        """.trimIndent()

        val base = ParsedReceiptDraft(
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://consultadfe.fazenda.rj.gov.br/consultaNFCe/QRCode?p=test"
        )
        val parsed = FiscalReceiptParser.parseSefazHtml(jsfHtml, base)

        assertEquals("PREZUNIC COMERCIAL LTDA", parsed.merchantName)
        assertEquals(765L, parsed.totalCents)
        assertEquals(1, parsed.items.size)
        assertEquals("PAO FRANCES KG", parsed.items[0].name)
        assertNull(parsed.enrichmentNote)
    }

    @Test
    fun `parseSefazHtml extracts merchant and items from plain DANFE text fallback`() {
        val plainDanfeHtml = """
            <html>
              <body>
                <div>DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA</div>
                <div>SUPERMERCADO EXEMPLO RJ SA</div>
                <div>CNPJ: 12.345.678/0001-90</div>
                <div>Filtrar itens...</div>
                <div>CENOURA kg KG (Código: R00001112205 ) Qtde.:0,4 UN: KG Vl. Unit.: 5,99 Vl. Total 2,39</div>
                <div>LEITE CONDENSADO 395G (Código: R00001759796 ) Qtde.:1 UN: UN Vl. Unit.: 5,69 Vl. Total 5,69</div>
                <div>Valor total R$: 8,08</div>
                <div>Valor a pagar R$: 8,08</div>
                <div>Emissão: 26/11/2026 21:40:49-03:00</div>
              </body>
            </html>
        """.trimIndent()

        val base = ParsedReceiptDraft(
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://consultadfe.fazenda.rj.gov.br/consultaNFCe/QRCode?p=test"
        )
        val parsed = FiscalReceiptParser.parseSefazHtml(plainDanfeHtml, base)

        assertEquals("SUPERMERCADO EXEMPLO RJ SA", parsed.merchantName)
        assertEquals("12.345.678/0001-90", parsed.merchantCnpj)
        assertEquals(808L, parsed.totalCents)
        assertEquals(2, parsed.items.size)
        assertEquals("CENOURA kg KG", parsed.items[0].name)
        assertEquals("0,4", parsed.items[0].quantityText)
        assertEquals(239L, parsed.items[0].totalCents)
        assertEquals("LEITE CONDENSADO 395G", parsed.items[1].name)
        assertEquals(569L, parsed.items[1].totalCents)
        assertNull(parsed.enrichmentNote)
    }
}
