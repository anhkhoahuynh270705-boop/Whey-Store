package com.gymstore.report.service.impl;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import com.gymstore.common.security.JwtUser;
import com.gymstore.report.mapper.ReportParamMapper;
import com.gymstore.report.service.IReportService;
import com.gymstore.report.service.ReportDataSyncService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.export.JRPdfExporter;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.export.SimplePdfExporterConfiguration;
import net.sf.jasperreports.export.SimpleXlsxReportConfiguration;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ReportServiceImpl implements IReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportServiceImpl.class);

    DataSource dataSource;
    ReportParamMapper reportParamMapper;
    ReportDataSyncService syncService;
    Map<String, JasperReport> compiledCache = new ConcurrentHashMap<>();

    @Override
    public byte[] generateRevenue(LocalDate from, LocalDate to, String format) throws Exception {
        syncService.syncAllOrders(currentBearerToken());
        Map<String, Object> params = reportParamMapper.revenueParams(from, to, null);
        byte[] bytes = generateReport("revenue", params, format);
        syncService.recordHistory("revenue", "from=" + from + ",to=" + to, format, JwtUser.userId(), bytes.length);
        return bytes;
    }

    @Override
    public byte[] generateInvoice(Long orderId) throws Exception {
        syncService.syncOrderById(orderId, currentBearerToken());
        Map<String, Object> params = reportParamMapper.invoiceParams(orderId);
        byte[] bytes = generateReport("invoice", params, "pdf");
        syncService.recordHistory("invoice", "orderId=" + orderId, "pdf", JwtUser.userId(), bytes.length);
        return bytes;
    }

    @Override
    public byte[] generateInventory(String format) throws Exception {
        syncService.syncInventory(currentBearerToken());
        byte[] bytes = generateReport("inventory", reportParamMapper.emptyParams(), format);
        syncService.recordHistory("inventory", "", format, JwtUser.userId(), bytes.length);
        return bytes;
    }

    @Override
    public byte[] generateTopProducts(LocalDate from, LocalDate to, int limit, String format) throws Exception {
        syncService.syncAllOrders(currentBearerToken());
        Map<String, Object> params = reportParamMapper.topProductsParams(from, to, limit);
        byte[] bytes = generateReport("top-products", params, format);
        syncService.recordHistory("top-products", "from=" + from + ",to=" + to + ",limit=" + limit, format, JwtUser.userId(), bytes.length);
        return bytes;
    }

    private byte[] generateReport(String reportName, Map<String, Object> params, String format) throws Exception {
        log.info("Tạo báo cáo: {} format={}", reportName, format);
        JasperReport jasperReport = compiledCache.computeIfAbsent(reportName, this::compileReport);
        JasperPrint jasperPrint;
        try (Connection conn = dataSource.getConnection()) {
            jasperPrint = JasperFillManager.fillReport(jasperReport, params, conn);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if ("xlsx".equalsIgnoreCase(format)) {
            JRXlsxExporter exporter = new JRXlsxExporter();
            exporter.setExporterInput(new SimpleExporterInput(jasperPrint));
            exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
            SimpleXlsxReportConfiguration cfg = new SimpleXlsxReportConfiguration();
            cfg.setOnePagePerSheet(false);
            cfg.setDetectCellType(true);
            exporter.setConfiguration(cfg);
            exporter.exportReport();
        } else {
            JRPdfExporter exporter = new JRPdfExporter();
            exporter.setExporterInput(new SimpleExporterInput(jasperPrint));
            exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
            SimplePdfExporterConfiguration cfg = new SimplePdfExporterConfiguration();
            cfg.setMetadataTitle("GymStore Report");
            exporter.setConfiguration(cfg);
            exporter.exportReport();
        }

        return out.toByteArray();
    }

    private JasperReport compileReport(String reportName) {
        String resourcePath = "/reports/" + reportName + ".jrxml";
        try (InputStream jrxmlStream = getClass().getResourceAsStream(resourcePath)) {
            if (jrxmlStream == null) {
                throw new IllegalArgumentException("Không tìm thấy báo cáo: " + resourcePath);
            }
            return JasperCompileManager.compileReport(jrxmlStream);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể biên dịch mẫu báo cáo: " + resourcePath, e);
        }
    }

    private String currentBearerToken() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return jwtAuth.getToken().getTokenValue();
        }
        return null;
    }
}
