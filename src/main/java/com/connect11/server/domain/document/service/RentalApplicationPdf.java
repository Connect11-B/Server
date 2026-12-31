package com.connect11.server.domain.document.service;

import com.connect11.server.domain.document.dto.RentalApplicationForm;
import com.connect11.server.domain.document.exception.DocumentErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RentalApplicationPdf {

    private static final ClassPathResource TEMPLATE = new ClassPathResource("document/rental-application.pdf");
    private static final ClassPathResource MYEONGJO = new ClassPathResource("document/fonts/NanumMyeongjo-Regular.ttf");
    private static final ClassPathResource GOTHIC = new ClassPathResource("document/fonts/NanumGothic-Regular.ttf");
    // 양식의 바탕과 나눔명조의 높이 차이를 보정해 학번과 이름을 같은 줄로 읽을 수 있게 한다.
    private static final float APPLICANT_BASELINE = 732.1f;

    public byte[] generate(RentalApplicationForm form, byte[] signaturePng) {
        // PDFBox가 문서별로 사용한 글자만 포함하므로 글꼴 객체를 신청 간에 공유하지 않는다.
        try (PDDocument document = Loader.loadPDF(TEMPLATE.getContentAsByteArray());
             var myeongjoStream = MYEONGJO.getInputStream();
             var gothicStream = GOTHIC.getInputStream()) {
            var myeongjo = PDType0Font.load(document, myeongjoStream);
            var gothic = PDType0Font.load(document, gothicStream);
            var signature = PDImageXObject.createFromByteArray(document, signaturePng, "signature.png");
            try (var page = new PDPageContentStream(document, document.getPage(0),
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                var fields = new ApplicationText(page, myeongjo);
                writeApplicant(fields, form);
                writeDate(fields, form.pickupDate(), 173, 440.35f);
                writeDate(fields, form.returnDate(), 167, 159.86f);
                var text = new ApplicationText(page, gothic);
                text.column(166, 216, form.itemName(), form.assetCode());
                text.column(373, 171, form.purpose());
                drawSignature(page, signature);
                text.write(121, 110, 10, "신청일 " + form.applicationDate()
                        + "    ·    대여일과 반납일은 신청 시점의 예정일입니다.");
            }
            var output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException | IllegalArgumentException exception) {
            log.error("대여 신청서 PDF 생성 실패", exception);
            throw new BusinessException(DocumentErrorCode.DOCUMENT_GENERATION_FAILED);
        }
    }

    private static void writeApplicant(ApplicationText text, RentalApplicationForm form) throws IOException {
        String number = form.studentNumber();
        if (number != null && number.matches("[0-9]{4}")) {
            text.center(307, APPLICANT_BASELINE, 13, number.substring(0, 1));
            text.center(355, APPLICANT_BASELINE, 13, number.substring(1, 2));
            text.center(392, APPLICANT_BASELINE, 13, number.substring(2));
        }
        String name = text.printable(form.applicantName());
        float size = Math.min(13, 72 / text.width(name, 1));
        if (size < 8) {
            text.write(511, APPLICANT_BASELINE, 11, "비고 참조");
            text.write(121, 93, 8, "이름  " + name);
        } else {
            text.write(511, APPLICANT_BASELINE, size, name);
        }
    }

    private static void writeDate(ApplicationText text, LocalDate date, float x, float y) throws IOException {
        text.center(x, y, 12, Integer.toString(date.getYear()));
        text.center(x + 49, y, 12, Integer.toString(date.getMonthValue()));
        text.center(x + 97, y, 12, Integer.toString(date.getDayOfMonth()));
    }

    private static void drawSignature(PDPageContentStream page, PDImageXObject signature) throws IOException {
        // 첫 행 서명란의 안쪽 58 x 44pt에 원본 비율을 유지해 배치한다.
        float scale = Math.min(58f / signature.getWidth(), 44f / signature.getHeight());
        float width = scale * signature.getWidth();
        float height = scale * signature.getHeight();
        page.drawImage(signature, 498 - width / 2, 373 - height / 2, width, height);
    }
}
