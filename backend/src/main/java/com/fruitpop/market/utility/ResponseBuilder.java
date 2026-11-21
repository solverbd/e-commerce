package com.fruitpop.market.utility;

import com.fruitpop.market.dto.ErrorResponseDTO;
import com.fruitpop.market.dto.ResponseDto;
import com.fruitpop.market.model.PageResult;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class ResponseBuilder {
    private final Clock clock;
    public ResponseBuilder(Clock clock) { this.clock = clock; }

    public ResponseDto<?> success(HttpStatus status, Object body) {
        var reason = status.getReasonPhrase();
        if (body instanceof PageResult<?> p) {
            return new ResponseDto<>(clock.millis(), status.value(), reason, reason, p.content(), p.content().size(),
                p.totalElements(), new ResponseDto.Pagination(p.page(), p.size(), p.totalPages(), p.hasNext(), p.hasPrevious()), null);
        }
        return new ResponseDto<>(clock.millis(), status.value(), reason, reason, body,
            body instanceof Collection<?> items ? items.size() : null, null, null, null);
    }

    /** Also used by the security chain before MVC has selected a controller. */
    public Object failure(boolean versioned, HttpStatus status, String message, List<ErrorResponseDTO> fields) {
        return versioned ? new ResponseDto<>(clock.millis(), status.value(), status.getReasonPhrase(), message,
            null, null, null, null, fields.isEmpty() ? null : List.copyOf(fields)) : Map.of("message", message);
    }
}
