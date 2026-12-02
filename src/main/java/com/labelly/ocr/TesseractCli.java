package com.labelly.ocr;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TesseractCli {

    private static final Pattern ROTATE = Pattern.compile("Rotate:\\s*(\\d+)");

    private record Result(int exitCode, String stdout) {
    }

    private final String command;
    private final String languages;
    private final String tessdataPath;
    private final int timeoutSeconds;

    public TesseractCli(String command, String languages, String tessdataPath, int timeoutSeconds) {
        this.command = command;
        this.languages = languages;
        this.tessdataPath = tessdataPath;
        this.timeoutSeconds = timeoutSeconds;
    }

    public List<OcrWord> recognize(byte[] image, int pageSegmentationMode) throws IOException, InterruptedException {
        Result result = execute(image, List.of(
                "-l", languages,
                "--psm", Integer.toString(pageSegmentationMode),
                "--oem", "1",
                "tsv"));
        if (result.exitCode() != 0) {
            throw new IOException("Tesseract exited with code " + result.exitCode());
        }
        return parseTsv(result.stdout());
    }

    public int detectRotation(byte[] image) throws IOException, InterruptedException {
        Result result = execute(image, List.of("--psm", "0"));
        if (result.exitCode() != 0) {
            return -1;
        }
        Matcher matcher = ROTATE.matcher(result.stdout());
        if (!matcher.find()) {
            return -1;
        }
        int degrees = Integer.parseInt(matcher.group(1));
        return degrees % 90 == 0 ? degrees % 360 : -1;
    }

    private Result execute(byte[] image, List<String> extraArgs) throws IOException, InterruptedException {
        List<String> args = new ArrayList<>();
        args.add(command);
        args.add("stdin");
        args.add("stdout");
        args.add("--dpi");
        args.add("300");
        if (tessdataPath != null && !tessdataPath.isBlank()) {
            args.add("--tessdata-dir");
            args.add(tessdataPath);
        }
        args.addAll(extraArgs);

        ProcessBuilder builder = new ProcessBuilder(args);
        builder.environment().put("OMP_THREAD_LIMIT", "1");
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process process = builder.start();

        Thread writer = new Thread(() -> {
            try (OutputStream out = process.getOutputStream()) {
                out.write(image);
            } catch (IOException ignored) {
            }
        }, "tesseract-stdin");
        writer.setDaemon(true);
        writer.start();

        CompletableFuture<byte[]> reader = CompletableFuture.supplyAsync(() -> {
            try {
                return process.getInputStream().readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });

        byte[] output;
        try {
            output = reader.get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            process.destroyForcibly();
            throw new IOException("Tesseract timed out after " + timeoutSeconds + " seconds");
        } catch (ExecutionException e) {
            process.destroyForcibly();
            throw new IOException("Could not read Tesseract output", e.getCause());
        }
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly();
        }
        return new Result(process.exitValue(), new String(output, StandardCharsets.UTF_8));
    }

    static List<OcrWord> parseTsv(String tsv) {
        List<OcrWord> words = new ArrayList<>();
        String[] rows = tsv.split("\\R");
        for (int i = 1; i < rows.length; i++) {
            String[] cols = rows[i].split("\t", -1);
            if (cols.length < 12) {
                continue;
            }
            try {
                int level = Integer.parseInt(cols[0].trim());
                if (level != 5) {
                    continue;
                }
                String text = cols[11].strip();
                if (text.isEmpty()) {
                    continue;
                }
                words.add(new OcrWord(
                        text,
                        Integer.parseInt(cols[6].trim()),
                        Integer.parseInt(cols[7].trim()),
                        Integer.parseInt(cols[8].trim()),
                        Integer.parseInt(cols[9].trim()),
                        Double.parseDouble(cols[10].trim()),
                        Integer.parseInt(cols[2].trim()),
                        Integer.parseInt(cols[3].trim()),
                        Integer.parseInt(cols[4].trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        return words;
    }
}
