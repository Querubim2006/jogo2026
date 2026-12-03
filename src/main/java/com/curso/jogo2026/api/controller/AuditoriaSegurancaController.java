package com.curso.jogo2026.api.controller;

import com.curso.jogo2026.api.dto.EventoSegurancaResponse;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.dto.PaginaResponse;
import com.curso.jogo2026.service.ConsultaAuditoriaSegurancaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.function.Function;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/auditoria-seguranca")
@Tag(name = "Auditoria de segurança", description = "Consulta administrativa paginada de eventos")
public class AuditoriaSegurancaController {
    private final ConsultaAuditoriaSegurancaService service;

    public AuditoriaSegurancaController(ConsultaAuditoriaSegurancaService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Consultar eventos de segurança", description =
            "Filtra opcionalmente por tipo. O resultado não expõe o hash de correlação do login.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Página de eventos"),
            @ApiResponse(responseCode = "403", description = "Acesso reservado a ADMINISTRADOR")})
    public PaginaResponse<EventoSegurancaResponse> consultar(
            @RequestParam(required = false) TipoEventoSeguranca tipo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("ocorridoEm"), Sort.Order.desc("id")));
        return PaginaResponse.de(service.consultar(tipo, pageable),
                (Function<com.curso.jogo2026.domain.EventoSeguranca,
                        EventoSegurancaResponse>) EventoSegurancaResponse::de);
    }
}
