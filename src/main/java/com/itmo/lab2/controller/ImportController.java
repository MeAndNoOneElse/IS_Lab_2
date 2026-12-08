package com.itmo.lab2.controller;

import com.itmo.lab2.entity.ImportHistory;
import com.itmo.lab2.entity.User;
import com.itmo.lab2.entity.User.Role;
import com.itmo.lab2.repository.ImportHistoryRepository;
import com.itmo.lab2.security.UserPrincipal;
import com.itmo.lab2.service.ImportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Контроллер импорта существ и просмотра истории импорта.
 */
@Controller
public class ImportController {

    @Autowired
    private ImportService importService;

    @Autowired
    private ImportHistoryRepository historyRepository;

    @GetMapping("/import")
    public String importPage() {
        return "import";
    }

    @PostMapping("/import")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public String importFile(@RequestParam("file") MultipartFile file,
                             @AuthenticationPrincipal UserPrincipal principal,
                             RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Файл не выбран");
            return "redirect:/import";
        }

        ImportService.ImportResult result = importService.importFromFile(file, principal.getUser());

        if (result.isSuccess()) {
            redirectAttributes.addFlashAttribute("success", result.getMessage());
        } else {
            redirectAttributes.addFlashAttribute("error", result.getMessage());
        }
        return "redirect:/import";
    }

    @GetMapping("/import/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public String importHistory(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        User user = principal.getUser();
        List<ImportHistory> history;
        if (user.isAdmin()) {
            history = historyRepository.findAllByOrderByCreatedAtDesc();
            model.addAttribute("isAdmin", true);
        } else {
            history = historyRepository.findByUserOrderByCreatedAtDesc(user);
            model.addAttribute("isAdmin", false);
        }
        model.addAttribute("history", history);
        return "import_history";
    }
}
