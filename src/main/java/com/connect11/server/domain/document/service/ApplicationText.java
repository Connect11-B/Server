package com.connect11.server.domain.document.service;

import com.connect11.server.domain.document.exception.DocumentErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;

record ApplicationText(PDPageContentStream page, PDFont font) {

    // 원본 네 행의 중심점. PDF 좌표는 용지 왼쪽 아래가 원점이다.
    private static final float[] ROW_CENTERS = {373, 320, 266.5f, 217};
    private static final float MIN_SIZE = 6.5f;

    String printable(String value) throws IOException {
        String text = Normalizer.normalize(value, Normalizer.Form.NFC).replaceAll("[\\s\\p{Cc}]+", " ").strip();
        try {
            font.getStringWidth(text);
        } catch (IllegalArgumentException exception) {
            // 서명한 내용을 대체 문자로 바꾸거나 누락한 문서를 보관하지 않는다.
            throw new BusinessException(DocumentErrorCode.DOCUMENT_UNSUPPORTED_CHARACTER);
        }
        return text;
    }

    float width(String text, float size) throws IOException {
        return font.getStringWidth(text) * size / 1000;
    }

    void write(float x, float y, float size, String text) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.newLineAtOffset(x, y);
        page.showText(text);
        page.endText();
    }

    void center(float x, float y, float size, String text) throws IOException {
        write(x - width(text, size) / 2, y, size, text);
    }

    void column(float centerX, float maxWidth, String... values) throws IOException {
        List<String> paragraphs = new ArrayList<>();
        for (String value : values) {
            paragraphs.add(printable(value));
        }
        // 한 신청은 한 물품이다. 긴 사유는 가로선을 피해 다음 행으로 이어 쓴다.
        for (float size : new float[]{11, 9, 8, MIN_SIZE}) {
            int linesPerRow = (int) (42 / (size * 1.2f));
            List<String> lines = new ArrayList<>();
            for (String paragraph : paragraphs) {
                wrap(lines, paragraph, size, maxWidth);
            }
            if (lines.size() > ROW_CENTERS.length * linesPerRow) {
                continue;
            }
            for (int first = 0; first < lines.size(); first += linesPerRow) {
                int count = Math.min(linesPerRow, lines.size() - first);
                float middle = ROW_CENTERS[first / linesPerRow];
                for (int i = 0; i < count; i++) {
                    float baseline = middle + ((count - 1) / 2f - i) * size * 1.2f - size * 0.35f;
                    center(centerX, baseline, size, lines.get(first + i));
                }
            }
            return;
        }
        throw new BusinessException(DocumentErrorCode.DOCUMENT_GENERATION_FAILED);
    }

    private void wrap(List<String> lines, String text, float size, float maxWidth) throws IOException {
        int start = 0;
        float used = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            float advance = width(Character.toString(codePoint), size);
            if (used + advance > maxWidth) {
                // 마지막 크기에서는 500자까지 담을 수 있도록 공백 없는 문자열과 같이 처리한다.
                int space = text.lastIndexOf(' ', i);
                int end = size > MIN_SIZE && space > start ? space : i;
                lines.add(text.substring(start, end).strip());
                start = text.charAt(end) == ' ' ? end + 1 : end;
                i = start;
                used = 0;
                continue;
            }
            used += advance;
            i += Character.charCount(codePoint);
        }
        if (start < text.length()) {
            lines.add(text.substring(start));
        }
    }
}
