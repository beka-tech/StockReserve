package et.stockreserve.api.error;

import org.springframework.web.bind.annotation.RestControllerAdvice;
@RestControllerAdvice
public class ApiExceptionHandler {
    // TODO D2: translate ConstraintViolationException and unexpected failures into ProblemDetail.
    // Preserve normal MVC 400/404/405 errors; never expose stack traces.
}
