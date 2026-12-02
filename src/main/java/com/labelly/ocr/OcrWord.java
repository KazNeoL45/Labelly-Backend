package com.labelly.ocr;

public record OcrWord(
        String text,
        int left,
        int top,
        int width,
        int height,
        double conf,
        int block,
        int paragraph,
        int line) {
}
