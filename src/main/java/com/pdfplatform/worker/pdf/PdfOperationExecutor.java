package com.pdfplatform.worker.pdf;

import com.pdfplatform.common.JobType;
import com.pdfplatform.exception.ApiException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class PdfOperationExecutor {

    public byte[] execute(JobType type, List<Path> inputPaths, Map<String, String> parameters) throws IOException {
        return switch (type) {
            case MERGE -> merge(inputPaths);
            case SPLIT -> split(inputPaths.get(0), parameters);
            case COMPRESS -> compress(inputPaths.get(0));
            case IMAGE_TO_PDF -> imagesToPdf(inputPaths);
        };
    }

    private byte[] merge(List<Path> paths) throws IOException {
        PDFMergerUtility merger = new PDFMergerUtility();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        merger.setDestinationStream(out);
        for (Path path : paths) {
            merger.addSource(path.toFile());
        }
        merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly());
        return out.toByteArray();
    }

    private byte[] split(Path pdfPath, Map<String, String> parameters) throws IOException {
        String range = parameters != null ? parameters.get("pageRange") : null;
        int from = 1;
        int to = 1;
        if (range != null && range.contains("-")) {
            String[] parts = range.split("-");
            from = Integer.parseInt(parts[0].trim());
            to = Integer.parseInt(parts[1].trim());
        }
        try (PDDocument source = Loader.loadPDF(pdfPath.toFile())) {
            int total = source.getNumberOfPages();
            from = Math.max(1, Math.min(from, total));
            to = Math.max(from, Math.min(to, total));
            try (PDDocument target = new PDDocument()) {
                for (int i = from; i <= to; i++) {
                    target.importPage(source.getPage(i - 1));
                }
                return saveToBytes(target);
            }
        }
    }

    private byte[] compress(Path pdfPath) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            return saveToBytes(document);
        }
    }

    private byte[] imagesToPdf(List<Path> imagePaths) throws IOException {
        try (PDDocument document = new PDDocument()) {
            for (Path imagePath : imagePaths) {
                BufferedImage image = ImageIO.read(imagePath.toFile());
                if (image == null) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid image: " + imagePath.getFileName());
                }
                float width = image.getWidth();
                float height = image.getHeight();
                PDPage page = new PDPage(new org.apache.pdfbox.pdmodel.common.PDRectangle(width, height));
                document.addPage(page);
                var contentStream = new org.apache.pdfbox.pdmodel.PDPageContentStream(document, page);
                var pdImage = org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
                        .createFromImage(document, image);
                contentStream.drawImage(pdImage, 0, 0, width, height);
                contentStream.close();
            }
            return saveToBytes(document);
        }
    }

    private byte[] saveToBytes(PDDocument document) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        document.save(out);
        return out.toByteArray();
    }

    public List<Path> resolveInputPaths(String inputFileIdsCsv, java.util.function.Function<java.util.UUID, Path> pathResolver) {
        List<Path> paths = new ArrayList<>();
        for (String id : inputFileIdsCsv.split(",")) {
            if (!id.isBlank()) {
                paths.add(pathResolver.apply(java.util.UUID.fromString(id.trim())));
            }
        }
        return paths;
    }
}
