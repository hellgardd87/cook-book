package ru.kultishov.cookbook.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ru.kultishov.cookbook.category.exception.CategoryAlreadyExistsException;
import ru.kultishov.cookbook.equipment.exception.EquipmentAlreadyExistsException;
import ru.kultishov.cookbook.product.exception.ProductAlreadyExistsException;
import ru.kultishov.cookbook.product.exception.ProductNotFoundException;
import ru.kultishov.cookbook.recipe.RecipeController;
import ru.kultishov.cookbook.recipe.exception.RecipeNotFoundException;
import ru.kultishov.cookbook.recipe.exception.RecipeValidationException;

import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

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
        return invalidRecipe(List.of(new FieldViolation(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler({
            CategoryAlreadyExistsException.class,
            ProductAlreadyExistsException.class,
            EquipmentAlreadyExistsException.class
    })
    public ProblemDetail handleAlreadyExists(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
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
        if (isRecipeRequest(request)) {
            return handleExceptionInternal(exception, invalidRecipe(errors), headers, HttpStatus.UNPROCESSABLE_CONTENT,
                    request);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "проверьте поле запроса.");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (!isRecipeRequest(request)) {
            return super.handleHttpMessageNotReadable(exception, headers, status, request);
        }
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

    private static boolean isRecipeRequest(WebRequest request) {
        return request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST)
                instanceof HandlerMethod handlerMethod
                && RecipeController.class.isAssignableFrom(handlerMethod.getBeanType());
    }

    private static ProblemDetail invalidRecipe(List<FieldViolation> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                "Проверьте поля запроса.");
        problem.setProperty("code", "VALIDATION_ERROR");
        problem.setProperty("errors", errors);
        return problem;
    }

    private record FieldViolation(String field, String message) {}
}
