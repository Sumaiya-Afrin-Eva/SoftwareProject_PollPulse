package com.pollpulse.voting;

import java.time.LocalDateTime;

/** The proof the voter keeps: the receipt code and the moment the ballot was stored. */
public record VoteReceiptResponse(String receiptCode, LocalDateTime castAt) {
}
