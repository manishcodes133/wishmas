package com.wishmas.matching;

import com.wishmas.common.exception.BusinessRuleException;

/** No valid assignment was found. Thrown before anything but the failure audit row is written, so that row is kept. */
class MatchingFailedException extends BusinessRuleException {

    MatchingFailedException(String message) {
        super(message);
    }
}
