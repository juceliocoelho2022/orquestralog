package com.orquestralog;

import java.util.stream.Collectors;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,e.getBindingResult().getFieldErrors().stream()
            .map(f->f.getField()+": "+f.getDefaultMessage()).collect(Collectors.joining("; ")));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class})
    ProblemDetail format(Exception e) {return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Formato inválido. Confira datas, números, identificadores e opções selecionadas.");}
    @ExceptionHandler({OptimisticLockingFailureException.class,DataIntegrityViolationException.class})
    ProblemDetail conflict(Exception e) {return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
        "Conflito ao salvar. O registro pode ter sido alterado ou contém um valor único já cadastrado. Atualize a tela.");}
}
