package badapodo.sugang.controller;

import badapodo.sugang.service.DemoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/demo")
@RequiredArgsConstructor
public class DemoController {

    private final DemoService demoService;

    @GetMapping("/hello")
    public String sayHello() {
        log.info("Request received in DemoController for /hello");
        String result = demoService.processHello();
        log.info("Request completed in DemoController for /hello, result: {}", result);
        return result;
    }
}
