package com.hartwig.actin.report.pdf.components

import com.hartwig.actin.report.pdf.ReportLabels
import com.hartwig.actin.report.pdf.util.Formats
import com.hartwig.actin.report.pdf.util.Styles
import com.itextpdf.kernel.geom.Rectangle
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfPage
import com.itextpdf.kernel.pdf.canvas.PdfCanvas
import com.itextpdf.kernel.pdf.xobject.PdfFormXObject
import com.itextpdf.layout.Canvas
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.properties.TextAlignment
import java.time.LocalDate

private const val FOOTER_PARAGRAPH_X = 25f
private const val FOOTER_PARAGRAPH_WIDTH = 425f

class Footer(private val reportDate: LocalDate, private val labels: ReportLabels) {

    private val footerTemplates: MutableList<FooterTemplate> = mutableListOf()

    fun render(page: PdfPage) {
        val canvas = PdfCanvas(page.lastContentStream, page.resources, page.document)
        val pageNumber = page.document.getPageNumber(page)
        val template = PdfFormXObject(Rectangle(0f, 0f, 450f, 35f))
        canvas.addXObjectAt(template, 50f, 18f)
        footerTemplates.add(FooterTemplate(pageNumber, template, reportDate, labels))
        canvas.release()
    }

    fun writePageCounts(document: PdfDocument) {
        val totalPageCount = document.numberOfPages
        for (tpl in footerTemplates) {
            tpl.renderFooter(document, totalPageCount)
        }
    }

    private class FooterTemplate(
        private val pageNumber: Int,
        private val template: PdfFormXObject,
        private val reportDate: LocalDate,
        private val labels: ReportLabels
    ) {
        fun renderFooter(document: PdfDocument, totalPageCount: Int) {
            val canvas = Canvas(template, document)

            val pageNumberParagraph = Paragraph().add("$pageNumber/$totalPageCount").addStyle(Styles.pageNumberStyle())
            canvas.showTextAligned(pageNumberParagraph, 0f, 0f, TextAlignment.LEFT)

            val researchDisclaimerParagraph = disclaimerParagraph(labels.footer.researchDisclaimer())
            val ctgovDisclaimerParagraph = labels.footer.ctgovDisclaimer(Formats.date(reportDate))?.let(::disclaimerParagraph)
            val attributionsParagraph = disclaimerParagraph(labels.footer.attributions())
            val offsets = listOfNotNull(20f.takeIf {ctgovDisclaimerParagraph != null}, 7f, 0f)

            listOfNotNull(researchDisclaimerParagraph, ctgovDisclaimerParagraph, attributionsParagraph)
                .zip(offsets)
                .forEach { (paragraph, offset) -> canvas.footerParagraph(paragraph, offset) }
       }

        private fun disclaimerParagraph(text: String) =
            Paragraph(text).setMaxWidth(FOOTER_PARAGRAPH_WIDTH).addStyle(Styles.disclaimerStyle())

        private fun Canvas.footerParagraph(paragraph: Paragraph, offset: Float) =
            showTextAligned(paragraph, FOOTER_PARAGRAPH_X, offset, TextAlignment.LEFT)
    }
}