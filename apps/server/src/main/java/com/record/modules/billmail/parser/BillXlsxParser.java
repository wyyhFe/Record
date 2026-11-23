package com.record.modules.billmail.parser;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 小米钱包账单 xlsx 解析器。
 * <p>真实样例（.sample-bill/2026.01.01-2026.11.20.xlsx）：
 * sheet「账单导出」，表头 6 列——账单日期 | 记账分类 | 分类子类 | 收支类型 | 备注 | 金额，
 * 全部为字符串单元格（日期 "yyyy-MM-dd HH:mm:ss"、金额为正数字符串，方向看收支类型列）。
 * 本解析器按表头名定位列（容忍列序变化），字符串/数值/日期单元格均兼容。</p>
 */
public final class BillXlsxParser {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DataFormatter FORMATTER = new DataFormatter();

    private static final String COL_DATE = "账单日期";
    private static final String COL_CATEGORY = "记账分类";
    private static final String COL_SUB_CATEGORY = "分类子类";
    private static final String COL_TYPE = "收支类型";
    private static final String COL_REMARK = "备注";
    private static final String COL_AMOUNT = "金额";

    private BillXlsxParser() {
    }

    /** 一行解析成功的账单。 */
    public record ParsedBillRow(
            LocalDate entryDate,
            String category,
            String subCategory,
            boolean income,
            String remark,
            BigDecimal amount
    ) {
    }

    /** 解析结果：rows=合法行；errors=逐行失败明细；skipped=空行+失败行合计。 */
    public record ParseResult(List<ParsedBillRow> rows, List<String> errors, int skipped) {
    }

    public static ParseResult parse(InputStream in) throws IOException {
        List<ParsedBillRow> rows = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int skipped = 0;
        try (Workbook workbook = WorkbookFactory.create(in)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IOException("xlsx 中没有任何工作表");
            }
            Sheet sheet = workbook.getSheetAt(0);
            int firstRow = sheet.getFirstRowNum();
            Row header = sheet.getRow(firstRow);
            if (header == null) {
                throw new IOException("表头行不存在");
            }
            Map<String, Integer> cols = new HashMap<>();
            for (Cell cell : header) {
                String name = FORMATTER.formatCellValue(cell).trim();
                if (!name.isEmpty() && !cols.containsKey(name)) {
                    cols.put(name, cell.getColumnIndex());
                }
            }
            Integer dateIdx = cols.get(COL_DATE);
            Integer typeIdx = cols.get(COL_TYPE);
            Integer amountIdx = cols.get(COL_AMOUNT);
            if (dateIdx == null || typeIdx == null || amountIdx == null) {
                throw new IOException("表头缺少必需列（账单日期/收支类型/金额），实际表头：" + cols.keySet());
            }
            Integer categoryIdx = cols.get(COL_CATEGORY);
            Integer subCategoryIdx = cols.get(COL_SUB_CATEGORY);
            Integer remarkIdx = cols.get(COL_REMARK);

            for (int r = firstRow + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || isEmptyRow(row)) {
                    skipped++;
                    continue;
                }
                String rowLabel = "第 " + (r + 1) + " 行";
                try {
                    LocalDate entryDate = parseDate(row.getCell(dateIdx), rowLabel);
                    String typeText = text(row.getCell(typeIdx));
                    boolean income;
                    if (typeText.contains("收入")) {
                        income = true;
                    } else if (typeText.contains("支出")) {
                        income = false;
                    } else {
                        throw new IllegalArgumentException("收支类型无法识别：" + typeText);
                    }
                    BigDecimal amount = parseAmount(row.getCell(amountIdx), rowLabel);
                    String category = categoryIdx == null ? "" : text(row.getCell(categoryIdx));
                    String subCategory = subCategoryIdx == null ? "" : text(row.getCell(subCategoryIdx));
                    String remark = remarkIdx == null ? "" : text(row.getCell(remarkIdx));
                    rows.add(new ParsedBillRow(entryDate, category, subCategory, income, remark, amount));
                } catch (IllegalArgumentException e) {
                    errors.add(rowLabel + "：" + e.getMessage());
                    skipped++;
                }
            }
        }
        return new ParseResult(rows, errors, skipped);
    }

    private static boolean isEmptyRow(Row row) {
        for (Cell cell : row) {
            if (cell != null && cell.getCellType() != org.apache.poi.ss.usermodel.CellType.BLANK
                    && !FORMATTER.formatCellValue(cell).trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static String text(Cell cell) {
        if (cell == null) {
            return "";
        }
        String value = FORMATTER.formatCellValue(cell).trim();
        return "null".equalsIgnoreCase(value) ? "" : value;
    }

    private static LocalDate parseDate(Cell cell, String rowLabel) {
        if (cell == null) {
            throw new IllegalArgumentException("账单日期为空");
        }
        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC
                && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }
        String value = text(cell);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("账单日期为空");
        }
        try {
            return LocalDateTime.parse(value, DATE_TIME_FMT).toLocalDate();
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException e2) {
                throw new IllegalArgumentException("账单日期格式无法解析：" + value);
            }
        }
    }

    private static BigDecimal parseAmount(Cell cell, String rowLabel) {
        String value = text(cell);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("金额为空");
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(value.replace(",", "").replace("￥", "").replace("¥", ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("金额无法解析：" + value);
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0：" + value);
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("金额最多两位小数：" + value);
        }
        return amount;
    }
}
