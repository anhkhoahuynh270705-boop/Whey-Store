package com.gymstore.report.service;

import java.time.LocalDate;

/**
 * Interface cho report service.
 */
public interface IReportService {

    byte[] generateRevenue(LocalDate from, LocalDate to, String format) throws Exception;

    byte[] generateInvoice(Long orderId) throws Exception;

    byte[] generateInventory(String format) throws Exception;

    byte[] generateTopProducts(LocalDate from, LocalDate to, int limit, String format) throws Exception;
}
