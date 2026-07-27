package cool.auv.authspringbootstarter.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import cool.auv.authspringbootstarter.service.CurrentUserRouteService;
import cool.auv.authspringbootstarter.vm.RouteVM;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CurrentUserControllerTests {

    @Test
    void returnsRoutesAsJsonRootArray() throws Exception {
        List<RouteVM> routes = List.of(new RouteVM().setPath("/allocation"));
        CurrentUserRouteService routeService =
                new CurrentUserRouteService(null, "管理系统", "i-uim:box") {
                    @Override
                    public List<RouteVM> getCurrentUserRoutes() {
                        return routes;
                    }
                };

        CurrentUserController controller = new CurrentUserController();
        ReflectionTestUtils.setField(controller, "currentUserRouteService", routeService);

        String responseJson = new ObjectMapper()
                .writeValueAsString(controller.getRoutes().getBody());

        assertThat(responseJson)
                .startsWith("[")
                .doesNotContain("\"data\"");
    }
}
