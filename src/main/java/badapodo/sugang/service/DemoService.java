package badapodo.sugang.service;

import badapodo.sugang.repository.DemoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DemoService {

    private final DemoRepository demoRepository;

    public String processHello() {
        log.info("Processing hello in DemoService...");
        String data = demoRepository.fetchData();
        log.info("Fetched data in DemoService: {}", data);
        return "Hello, " + data;
    }
}
