package org.example.roomiesync.config;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice
public class WebErrors {
  @ExceptionHandler(AccessDeniedException.class)
  @ResponseStatus(HttpStatus.FORBIDDEN)
  String denied(AccessDeniedException e, Model model) {
    model.addAttribute("message", e.getMessage());
    return "error";
  }

  @ExceptionHandler(IllegalArgumentException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  String invalid(IllegalArgumentException e, Model model) {
    model.addAttribute("message", e.getMessage());
    return "error";
  }

  @ExceptionHandler({
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class,
    DataIntegrityViolationException.class
  })
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  String invalidInput(Model model) {
    model.addAttribute("message", "Patikrinkite įvestus laukus. Įrašas gali jau egzistuoti.");
    return "error";
  }
}
