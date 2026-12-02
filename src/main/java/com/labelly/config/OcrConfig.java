package com.labelly.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.labelly.ocr.LabelScanner;
import com.labelly.ocr.TesseractCli;
import com.labelly.parser.LabelParser;

@Configuration
public class OcrConfig {

    @Bean
    TesseractCli tesseractCli(AppProperties props) {
        AppProperties.Ocr ocr = props.ocr();
        return new TesseractCli(ocr.command(), ocr.languages(), ocr.tessdataPath(), ocr.timeoutSeconds());
    }

    @Bean
    LabelParser labelParser() {
        return new LabelParser();
    }

    @Bean
    LabelScanner labelScanner(TesseractCli tesseractCli, LabelParser labelParser, AppProperties props) {
        AppProperties.Ocr ocr = props.ocr();
        return new LabelScanner(tesseractCli, labelParser, ocr.maxImageSide(), ocr.minWordConfidence());
    }
}
