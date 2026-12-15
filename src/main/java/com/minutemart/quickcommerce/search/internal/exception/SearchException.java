package com.minutemart.quickcommerce.search.internal.exception;

import com.minutemart.quickcommerce.search.internal.enums.SearchErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class SearchException extends BusinessException {

    public SearchException(HttpStatus status, SearchErrorCode code) {
        super(status, code);
    }
}
