package pe.test.exchange.application.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.test.exchange.application.dto.ConversionHistoryResponse;
import pe.test.exchange.application.dto.ConversionRequest;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.application.service.ConversionApplicationService;

import java.util.List;

@RestController
@RequestMapping("/api/conversion")
@RequiredArgsConstructor
public class ConversionController {

    private final ConversionApplicationService conversionApplicationService;

    @PostMapping
    public ConversionResponse convert(@RequestBody ConversionRequest request) {
        return conversionApplicationService.convert(request);
    }

    @GetMapping
    public List<ConversionHistoryResponse> history() {
        return conversionApplicationService.history();
    }
}
