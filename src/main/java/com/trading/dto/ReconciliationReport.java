package com.trading.dto;

import com.trading.model.ReconciliationResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO wrapping the full reconciliation report.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationReport {

    private LocalDateTime generatedAt;
    private long totalReconciled;
    private long matched;
    private long mismatches;
    private long missing;
    private long errors;
    private List<ReconciliationResultDto> results;

    /** Summary stats per category */
    private Map<String, Long> summary;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationResultDto {
        private Long id;
        private String tradeId;
        private ReconciliationResult.ReconciliationStatus status;
        private String message;
        private LocalDateTime reconciledAt;

        public static ReconciliationResultDto from(ReconciliationResult r) {
            return ReconciliationResultDto.builder()
                    .id(r.getId())
                    .tradeId(r.getTradeId())
                    .status(r.getStatus())
                    .message(r.getMessage())
                    .reconciledAt(r.getReconciledAt())
                    .build();
        }
    }
}
