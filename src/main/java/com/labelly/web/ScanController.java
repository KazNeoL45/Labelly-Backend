package com.labelly.web;

import com.labelly.service.ScanService;
import com.labelly.web.Dtos.ScanResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/scan")
public class ScanController {

    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png");

    private final ScanService scans;

    public ScanController(ScanService scans) {
        this.scans = scans;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ScanResponse scan(@RequestParam("image") MultipartFile image) throws IOException {
        if (image.isEmpty()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "No image was received.");
        }
        String type = image.getContentType();
        if (type == null || !ALLOWED_TYPES.contains(type.toLowerCase())) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG or PNG images are supported.");
        }
        ScanService.Result result = scans.scan(image.getBytes());
        return new ScanResponse(
                result.name(),
                result.phone(),
                result.nameHeight(),
                result.lowQuality(),
                result.contactFound(),
                result.phoneMasked(),
                result.smsStatus(),
                result.smsOk(),
                result.noticeId());
    }
}
