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
 * 文档解析：PDF(PDFBox) / Word docx(POI) / Markdown / TXT。
 * 负责把磁盘上的文件转成纯文本字符串，供后续切片使用。
 */
@Component
public class DocumentParser {

    /**
     * 按文件类型解析成文本。
     *
     * @param path     文件路径
     * @param fileType 文件类型：pdf / docx / md / txt
     * @return 解析出的纯文本
     */
    public String parse(Path path, String fileType) {
        try {
            String type = fileType == null ? "" : fileType.toLowerCase();
            switch (type) {
                case "md":
                case "txt":
                    // md 和 txt 直接按 UTF-8 读取整个文件
                    return Files.readString(path, StandardCharsets.UTF_8);
                case "pdf":
                    return parsePdf(path);
                case "docx":
                    return parseDocx(path);
                default:
                    throw new BizException("不支持的文件类型：" + fileType + "（支持 pdf、docx、md、txt）");
            }
        } catch (BizException e) {
            throw e; // 业务异常原样抛出
        } catch (Exception e) {
            // 其他异常（文件损坏、IO 错误等）统一包装成业务异常
            throw new BizException("文档解析失败：" + e.getMessage());
        }
    }

    /** 用 PDFBox 抽取 PDF 文字；setSortByPosition(true) 表示按页面坐标顺序输出，避免乱序 */
    private String parsePdf(Path path) throws Exception {
        try (PDDocument doc = Loader.loadPDF(path.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(doc);
        }
    }

    /**
     * 用 Apache POI 解析 docx：
     * 按文档正文顺序遍历元素，段落取文字，表格按行输出，单元格之间用 " | " 分隔。
     */
    private String parseDocx(Path path) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = Files.newInputStream(path); XWPFDocument doc = new XWPFDocument(in)) {
            for (IBodyElement element : doc.getBodyElements()) {
                if (element instanceof XWPFParagraph p) {
                    // 普通段落
                    String text = p.getText();
                    if (text != null && !text.isBlank()) {
                        sb.append(text).append('\n');
                    }
                } else if (element instanceof XWPFTable table) {
                    // 表格：每一行输出为 “单元格1 | 单元格2 | ...”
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
