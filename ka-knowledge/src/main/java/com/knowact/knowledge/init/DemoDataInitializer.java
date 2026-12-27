package com.knowact.knowledge.init;

import com.knowact.knowledge.entity.KbDocument;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.mapper.KbDocumentMapper;
import com.knowact.knowledge.mapper.KnowledgeBaseMapper;
import com.knowact.knowledge.service.IngestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 首次启动时把 docs/samples 下的示例文档导入种子知识库（已存在同名文档则跳过）。
 * 实现 ApplicationRunner：Spring Boot 启动完成后会自动调用 run() 方法一次。
 * 可通过 knowact.demo.enabled=false 关闭。
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入
public class DemoDataInitializer implements ApplicationRunner {

    private final KnowledgeBaseMapper kbMapper;
    private final KbDocumentMapper docMapper;
    private final IngestService ingestService;

    /** 是否启用示例数据自动导入，默认 true */
    @Value("${knowact.demo.enabled:true}")
    private boolean enabled;
    /** 示例文档目录，默认 docs/samples（相对项目根目录） */
    @Value("${knowact.demo-dir:docs/samples}")
    private String demoDir;

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        Path dir = resolveDir();
        if (dir == null) {
            log.warn("未找到示例文档目录（{}），跳过演示数据初始化", demoDir);
            return;
        }
        try {
            // 种子知识库 1（租户 1 星辰科技）：导入除“云帆学员服务说明.md”以外的 6 份文档
            ingestKb(dir, 1L, 1L, 1L, "云帆学员服务说明.md", true);
            // 种子知识库 2（租户 2 云帆教育）：只导入“云帆学员服务说明.md”，用于演示多租户隔离
            ingestKb(dir, 2L, 2L, 5L, "云帆学员服务说明.md", false);
        } catch (Exception e) {
            log.error("演示数据初始化异常", e);
        }
    }

    /**
     * 把目录下符合条件的文件导入指定知识库。
     *
     * @param excludeYunfan true 表示排除云帆那份文件，false 表示只导入云帆那份文件
     */
    private void ingestKb(Path dir, Long kbId, Long tenantId, Long createdBy, String yunfanFile, boolean excludeYunfan) {
        KnowledgeBase kb = kbMapper.findByIdInternal(kbId);
        if (kb == null) {
            return;
        }
        List<Path> files;
        try (Stream<Path> stream = Files.list(dir)) {
            files = stream.filter(Files::isRegularFile)
                    .filter(p -> {
                        boolean isYunfan = p.getFileName().toString().equals(yunfanFile);
                        return excludeYunfan ? !isYunfan : isYunfan;
                    })
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (Exception e) {
            log.warn("读取示例文档目录失败：{}", e.getMessage());
            return;
        }
        for (Path file : files) {
            String name = file.getFileName().toString();
            // 已有同名文档就跳过（幂等，重启不会重复导入）
            if (docMapper.countByKbAndName(kbId, name) > 0) {
                continue;
            }
            String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
            if (!List.of("pdf", "docx", "md", "txt").contains(ext)) {
                continue;
            }
            try {
                KbDocument doc = new KbDocument();
                doc.setKbId(kbId);
                doc.setTenantId(tenantId);
                doc.setName(name);
                doc.setFileType(ext);
                doc.setFilePath(file.toAbsolutePath().toString());
                doc.setFileSize(Files.size(file));
                doc.setStatus("PENDING");
                doc.setCreatedBy(createdBy);
                docMapper.insert(doc);
                // 启动阶段用同步入库，保证启动完成时示例数据已可检索
                ingestService.ingestNow(doc.getId());
                log.info("示例文档已导入 kbId={} name={}", kbId, name);
            } catch (Exception e) {
                log.error("示例文档导入失败 kbId={} name={}", kbId, name, e);
            }
        }
        kbMapper.updateStats(kbId);
    }

    /** 依次尝试几个可能的相对路径，找到实际存在的示例文档目录 */
    private Path resolveDir() {
        String[] candidates = {demoDir, "../docs/samples", "docs/samples", "../../docs/samples"};
        for (String c : candidates) {
            Path p = Path.of(c).toAbsolutePath().normalize();
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        return null;
    }
}
