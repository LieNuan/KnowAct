package com.knowact.knowledge.parser;

import com.knowact.common.exception.BizException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档解析：PDF(PDFBox) / Word docx(POI) / Markdown / TXT
 */
@Component
public class DocumentParser {

    public String parse(Path path, String fileType) {
        try {
            String type = fileType == null ? "" : fileType.toLowerCase();
            switch (type) {
                case "md":
                case "txt":
                    return Files.readString(path, StandardCharsets.UTF_8);
                case "pdf":
                    return parsePdf(path);
                case "docx":
                    return parseDocx(path);
                default:
                    throw new BizException("不支持的文件类型：" + fileType + "（支持 pdf、docx、md、txt）");
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("文档解析失败：" + e.getMessage());
        }
    }

    private String parsePdf(Path path) throws Exception {
        try (PDDocument doc = Loader.loadPDF(path.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(doc);
        }
    }

    private String parseDocx(Path path) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = Files.newInputStream(path); XWPFDocument doc = new XWPFDocument(in)) {
            for (IBodyElement element : doc.getBodyElements()) {
                if (element instanceof XWPFParagraph p) {
                    String text = p.getText();
                    if (text != null && !text.isBlank()) {
                        sb.append(text).append('\n');
                    }
                } else if (element instanceof XWPFTable table) {
                    for (XWPFTableRow row : table.getRows()) {
                        List<String> cells = new ArrayList<>();
                        for (XWPFTableCell cell : row.getTableCells()) {
                            cells.add(cell.getText().replace("\n", " ").trim());
                        }
                        sb.append(String.join(" | ", cells)).append('\n');
                    }
                }
            }
        }
        return sb.toString();
    }
}
