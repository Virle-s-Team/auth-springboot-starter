package cool.auv.authspringbootstarter;

import cool.auv.authspringbootstarter.entity.SysPermission;
import com.wusemao.relatic.engine.CrudEngine;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AuthSpringBootStarterApplicationTests {

    @Autowired
    private CrudEngine crudEngine;

    @Test
    void contextLoads() {
        assertThat(crudEngine).isNotNull();
    }

    @Test
    void relaticCrudWorksThroughGeneratedDependencyChain() {
        SysPermission saved = crudEngine.save(SysPermission.class, Map.of(
                "title", "Relatic dependency chain",
                "permission", "relatic:test"
        ));

        assertThat(saved.getId()).isNotNull();
        assertThat(crudEngine.findById(SysPermission.class, saved.getId()).getTitle())
                .isEqualTo("Relatic dependency chain");
        crudEngine.deleteById(SysPermission.class, saved.getId());
    }

}
