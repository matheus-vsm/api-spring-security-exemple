package br.com.exemplo.securityapi.erro;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class TratadorErros {
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> autenticacao() {
        return ResponseEntity.status(401).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Credenciais ou token inválidos."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegado() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Seu perfil não permite esta operação.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validacao(MethodArgumentNotValidException exception) {
        var erro = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Verifique os campos informados.");
        erro.setProperty("campos", exception.getBindingResult().getFieldErrors().stream()
                .map(campo -> new CampoInvalido(campo.getField(), campo.getDefaultMessage())).toList());
        return erro;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail formato() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Formato de dados inválido.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail negocio(ResponseStatusException exception) {
        return ProblemDetail.forStatusAndDetail(exception.getStatusCode(), exception.getReason());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflito() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Os dados conflitam com um registro existente.");
    }

    public record CampoInvalido(
            String campo,
            String mensagem) {
    }
}
