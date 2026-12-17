package ru.kultishov.cookbook.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ru.kultishov.cookbook.category.CategoryController;
import ru.kultishov.cookbook.category.exception.CategoryAlreadyExistsException;
import ru.kultishov.cookbook.equipment.EquipmentController;
import ru.kultishov.cookbook.equipment.exception.EquipmentAlreadyExistsException;
import ru.kultishov.cookbook.product.ProductController;
import ru.kultishov.cookbook.product.exception.ProductAlreadyExistsException;
import ru.kultishov.cookbook.product.exception.ProductNotFoundException;
import ru.kultishov.cookbook.recipe.exception.InvalidRecipePhotoException;
import ru.kultishov.cookbook.recipe.exception.RecipeNotFoundException;
import ru.kultishov.cookbook.recipe.exception.RecipeValidationException;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final Set<Class<?>> DICTIONARY_CONTROLLERS = Set.of(
            CategoryController.class, EquipmentController.class, ProductController.class);
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    @ExceptionHandler(ProductNotFoundException.class)
    public ProblemDetail handleProductNotFound(ProductNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(RecipeNotFoundException.class)
    public ProblemDetail handleRecipeNotFound(RecipeNotFoundException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setProperty("code", "RECIPE_NOT_FOUND");
        problem.setProperty("errors", List.of());
        return problem;
    }

    @ExceptionHandler(RecipeValidationException.class)
    public ProblemDetail handleRecipeValidation(RecipeValidationException exception) {
        return validationError(HttpStatus.BAD_REQUEST,
                List.of(new FieldViolation(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler(InvalidRecipePhotoException.class)
    public ProblemDetail handleInvalidRecipePhoto(InvalidRecipePhotoException exception) {
        return validationError(HttpStatus.BAD_REQUEST,
                List.of(new FieldViolation(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler({
            CategoryAlreadyExistsException.class,
            ProductAlreadyExistsException.class,
            EquipmentAlreadyExistsException.class
    })
    public ProblemDetail handleAlreadyExists(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException exception,
                                                      HttpServletRequest request) {
        Object handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
        if (HttpMethod.DELETE.matches(request.getMethod())
                && handler instanceof HandlerMethod method
                && DICTIONARY_CONTROLLERS.contains(method.getBeanType())
                && exception.getMostSpecificCause() instanceof SQLException cause
                && FOREIGN_KEY_VIOLATION.equals(cause.getSQLState())) {
            return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                    "Запись используется в рецептах. Уберите её из рецептов и повторите удаление.");
        }
        return handleUnexpectedException(exception);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<FieldViolation> errors = exception.getBindingResult().getFieldErrors()
                .stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
        return handleExceptionInternal(exception, validationError(status, errors), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (exception.isForReturnValue()) {
            return super.handleHandlerMethodValidationException(exception, headers, status, request);
        }
        List<FieldViolation> errors = exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream().map(error -> {
                    String field = error instanceof FieldError fieldError
                            ? fieldError.getField() : result.getMethodParameter().getParameterName();
                    return new FieldViolation(field, error.getDefaultMessage());
                }))
                .toList();
        return handleExceptionInternal(exception, validationError(status, errors), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Не удалось прочитать тело запроса.");
        problem.setProperty("code", "INVALID_REQUEST");
        problem.setProperty("errors", List.of());
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(Exception exception) {
        log.error("Неопределенная ошибка при обработке запроса", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Что-то пошло не так");
    }

    private static ProblemDetail validationError(HttpStatusCode status, List<FieldViolation> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Проверьте поля запроса.");
        problem.setProperty("code", "VALIDATION_ERROR");
        problem.setProperty("errors", errors);
        return problem;
    }

    private record FieldViolation(String field, String message) {}
}
