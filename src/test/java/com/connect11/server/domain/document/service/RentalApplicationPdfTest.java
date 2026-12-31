package com.connect11.server.domain.document.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.connect11.server.domain.document.dto.RentalApplicationForm;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.PDFTextStripperByArea;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

class RentalApplicationPdfTest {

    private static final LocalDate PICKUP = LocalDate.of(2027, 12, 31);
    private final RentalApplicationPdf pdf = new RentalApplicationPdf();

    @Test
    void 학생과_날짜에는_나눔명조를_표와_비고에는_나눔고딕을_PDF에_포함한다() throws IOException {
        var glyphs = new ArrayList<TextPosition>();
        var reader = new PDFTextStripper() {
            @Override
            protected void processTextPosition(TextPosition position) {
                glyphs.add(position);
            }
        };
        try (var document = Loader.loadPDF(pdf.generate(form("1208", "홍길동", "발표"), signature()))) {
            reader.getText(document);
            // 원본 양식에 인쇄된 글자는 제외하고 새로 쓴 영역의 글꼴을 확인한다.
            assertEmbeddedFont(glyphs, new Rectangle(510, 90, 75, 30), "NanumMyeongjo");
            assertEmbeddedFont(glyphs, new Rectangle(150, 385, 40, 23), "NanumMyeongjo");
            assertEmbeddedFont(glyphs, new Rectangle(145, 665, 40, 25), "NanumMyeongjo");
            assertEmbeddedFont(glyphs, new Rectangle(55, 445, 404, 48), "NanumGothic");
            assertEmbeddedFont(glyphs, new Rectangle(120, 720, 425, 25), "NanumGothic");
        }
    }

    @Test
    void 원본_한_장에_학생_정보와_연도가_다른_예정일과_서명을_배치한다() throws IOException {
        var form = form(null, "1208홍길동", "발표 자료 제작");
        try (var document = Loader.loadPDF(pdf.generate(form, signature()))) {
            assertThat(document.getNumberOfPages()).isOne();
            var page = document.getPage(0);
            assertThat(page.getMediaBox().getWidth()).isCloseTo(595.2f, within(0.1f));
            assertThat(page.getMediaBox().getHeight()).isCloseTo(841.8f, within(0.1f));

            var fields = new PDFTextStripperByArea();
            fields.setSortByPosition(true);
            fields.addRegion("학생", new Rectangle(295, 90, 295, 30));
            fields.addRegion("대여", new Rectangle(64, 385, 250, 23));
            fields.addRegion("반납", new Rectangle(64, 665, 250, 25));
            fields.addRegion("비고", new Rectangle(64, 710, 490, 55));
            fields.extractRegions(page);
            assertThat(compact(fields, "학생")).isEqualTo("1학년2반08번호이름:홍길동");
            assertThat(compact(fields, "대여")).contains("2027년12월31일");
            assertThat(compact(fields, "반납")).contains("2028년1월2일");
            assertThat(compact(fields, "비고")).contains("신청일2027-12-30", "예정일");
            assertThat(new PDFTextStripper().getText(document)).contains("기자재관리위원회").doesNotContain("2026");

            // 가로세로 2:1인 서명에서 중앙은 채워지고 상하 여백은 흰색으로 남는다.
            var image = new PDFRenderer(document).renderImage(0);
            assertThat(image.getRGB(498, 469)).isEqualTo(Color.BLUE.getRGB());
            assertThat(image.getRGB(498, 450)).isEqualTo(Color.WHITE.getRGB());
            assertThat(image.getRGB(498, 488)).isEqualTo(Color.WHITE.getRGB());
        }
    }

    @Test
    void 한글_사유_500자를_다른_칸으로_넘기거나_생략하지_않는다() throws IOException {
        String purpose = "한".repeat(499) + "끝";
        try (var document = Loader.loadPDF(pdf.generate(form("2301", "학생", purpose), signature()))) {
            var fields = new PDFTextStripperByArea();
            fields.addRegion("사유", new Rectangle(282, 443, 182, 204));
            fields.extractRegions(document.getPage(0));
            assertThat(compact(fields, "사유")).isEqualTo(purpose);
        }
    }

    @Test
    void 저장된_학번을_우선하고_확인할_수_없는_학번은_만들지_않는다() {
        var form = form("2301", "2301 학생", "수업");
        assertThat(form.studentNumber()).isEqualTo("2301");
        assertThat(form.applicantName()).isEqualTo("학생");
        assertThat(form("2301", "1101학생", "수업").studentNumber()).isEqualTo("2301");
        assertThat(form(null, "학생", "수업").studentNumber()).isNull();
    }

    private static void assertEmbeddedFont(List<TextPosition> glyphs, Rectangle area, String fontName) {
        assertThat(glyphs).filteredOn(g -> area.contains(g.getX(), g.getY()) && !g.getUnicode().isBlank())
                .isNotEmpty()
                .allSatisfy(g -> {
                    assertThat(g.getFont().getName()).endsWith("+" + fontName);
                    assertThat(g.getFont().isEmbedded()).isTrue();
                });
    }

    private static String compact(PDFTextStripperByArea fields, String name) {
        return fields.getTextForRegion(name).replaceAll("\\s+", "");
    }

    private static RentalApplicationForm form(String number, String name, String purpose) {
        return new RentalApplicationForm(number, name, "노트북", "NB-001", purpose,
                PICKUP, PICKUP.plusDays(2), PICKUP.minusDays(1));
    }

    private static byte[] signature() throws IOException {
        var image = new BufferedImage(120, 60, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        graphics.setColor(Color.BLUE);
        graphics.fillRect(1, 1, 118, 58);
        graphics.dispose();
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }
}
