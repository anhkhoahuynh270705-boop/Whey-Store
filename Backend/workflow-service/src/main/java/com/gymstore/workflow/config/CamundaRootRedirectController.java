package com.gymstore.workflow.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Chuyển hướng root "/" thẳng vào Camunda Cockpit thay vì trang Welcome mặc định.
 */
@Controller
public class CamundaRootRedirectController {

    @GetMapping("/")
    public String redirectToCockpit() {
        return "redirect:/camunda/app/cockpit/default/";
    }
}
