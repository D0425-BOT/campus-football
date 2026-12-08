package com.campus.football.controller;

import com.campus.football.common.Result;
import com.campus.football.mapper.BizMapper;
import com.campus.football.service.CrudService;
import com.campus.football.util.AuthContext;
import com.campus.football.util.Dict;
import com.campus.football.util.NoGen;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 附件与文件管理（图 1-50 / 需求 F-3）。
 * 上传后写入 d27_attachment，文件落到本地 uploads 目录；按业务单据（biz_type + biz_id）归类。
 * 限制：单文件不超过 5MB，仅允许 JPG/PNG/PDF/DOCX/XLSX。
 */
@RestController
@RequestMapping("/api/file")
public class FileController {
    private static final List<String> ALLOW_EXT = Arrays.asList(
            "jpg", "jpeg", "png", "pdf", "docx", "xlsx");
    private static final long MAX_SIZE = 5L * 1024 * 1024;

    private final CrudService crud;
    private final BizMapper biz;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    public FileController(CrudService crud, BizMapper biz) { this.crud = crud; this.biz = biz; }

    private static long me() { Long id = AuthContext.userId(); return id == null ? -1L : id; }

    @PostMapping("/upload")
    public Result<?> upload(@RequestParam("file") MultipartFile file,
                            @RequestParam(defaultValue = "其他") String bizType,
                            @RequestParam(defaultValue = "0") long bizId) throws Exception {
        if (file == null || file.isEmpty()) return new Result<>(400, "上传失败：请选择文件", null);
        if (file.getSize() > MAX_SIZE) return new Result<>(400, "上传被拦下：单个文件不得超过 5MB", null);

        // d27_attachment.biz_type 是 TINYINT，按字典转码（前端可传中文语义，也可直接传码值）
        Integer bizCode = Dict.codeOf(Dict.BIZ_TYPE, bizType);
        if (bizCode == null || !Dict.BIZ_TYPE.containsValue(bizCode))
            return new Result<>(400, "上传被拦下：业务类型只能是 "
                    + String.join(" / ", Dict.BIZ_TYPE.keySet()) + "，当前为 " + bizType, null);

        String origin = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = origin.contains(".") ? origin.substring(origin.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOW_EXT.contains(ext))
            return new Result<>(400, "上传被拦下：仅支持 JPG / PNG / PDF / DOCX / XLSX，当前为 " + ext, null);

        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        Path dir = Paths.get(uploadDir, month).toAbsolutePath();
        Files.createDirectories(dir);

        // 文件名统一重命名：单据编号 + 类型 + 时间戳（需求 F-3 业务规则）
        String fileNo = NoGen.of("F");
        String stored = fileNo + "." + ext;
        File dest = dir.resolve(stored).toFile();
        file.transferTo(dest);

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("file_no", fileNo);
        row.put("biz_type", bizCode);
        row.put("biz_id", bizId);
        row.put("file_name", origin);
        row.put("file_url", uploadDir + "/" + month + "/" + stored);
        row.put("upload_by", me());
        row.put("file_size", file.getSize());
        row.put("mime_type", file.getContentType());
        Map<String, Object> saved = crud.create("d27_attachment", row);

        Map<String, Object> res = new LinkedHashMap<>(saved);
        res.put("biz_type_name", Dict.labelOf(Dict.BIZ_TYPE, bizCode));
        res.put("tip", "上传成功，已按「" + Dict.labelOf(Dict.BIZ_TYPE, bizCode) + " #" + bizId + "」归类");
        return Result.ok(res);
    }

    @GetMapping("/list")
    public Result<?> list(@RequestParam(required = false) String bizType,
                          @RequestParam(defaultValue = "0") long bizId) {
        Map<String, Object> cond = new LinkedHashMap<>();
        if (bizType != null && !bizType.isEmpty()) {
            Integer c = Dict.codeOf(Dict.BIZ_TYPE, bizType);
            if (c == null) return new Result<>(400, "查询被拦下：未知的业务类型 " + bizType, null);
            cond.put("biz_type", c);
        }
        if (bizId > 0) cond.put("biz_id", bizId);
        // 与下载接口同口径：学校端可看全部，其余端只能列出本人上传的附件元数据
        if (!"SCHOOL".equals(AuthContext.roleCode())) cond.put("upload_by", me());
        List<Map<String, Object>> rows =
                crud.list("d27_attachment", cond, null, Collections.emptyList(), "id DESC", 100, 0);
        for (Map<String, Object> r : rows)
            r.put("biz_type_name", Dict.labelOf(Dict.BIZ_TYPE, r.get("biz_type")));
        return Result.ok(rows);
    }

    /** 下载：学校端可下载全部，其余端只能下载本人上传的附件，防止枚举 id 窃取他人证据 */
    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> download(@PathVariable long id) throws Exception {
        Map<String, Object> row = crud.get("d27_attachment", id);
        if (row == null) return ResponseEntity.notFound().build();
        if (!"SCHOOL".equals(AuthContext.roleCode())) {
            Object uploader = row.get("upload_by");
            if (uploader == null || ((Number) uploader).longValue() != me())
                return ResponseEntity.status(403).build();
        }
        Path p = Paths.get(String.valueOf(row.get("file_url"))).toAbsolutePath();
        if (!Files.exists(p)) return ResponseEntity.notFound().build();
        Resource res = new FileSystemResource(p);
        String name = String.valueOf(row.getOrDefault("file_name", p.getFileName().toString()));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + java.net.URLEncoder.encode(name, StandardCharsets.UTF_8))
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(res);
    }
}
