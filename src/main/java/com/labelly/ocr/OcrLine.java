package com.labelly.ocr;

public record OcrLine(String text, int left, int top, int height, double meanConf) {
}
