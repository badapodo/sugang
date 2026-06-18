package badapodo.sugang.repository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

@Slf4j
@Repository
public class DemoRepository {

    public String fetchData() {
        log.info("Fetching data in DemoRepository...");
        // Simulated DB access
        return "Sugang DB Data";
    }
}
