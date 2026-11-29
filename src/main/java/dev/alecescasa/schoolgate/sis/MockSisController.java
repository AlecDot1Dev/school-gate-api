package dev.alecescasa.schoolgate.sis;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Demo profile only: a stand-in for a real school information system, so the sync can be shown
 * without one. Compared with the demo seed data, it moves Ana to another section, keeps the
 * others, and adds two new students.
 */
@RestController
@Profile("demo")
public class MockSisController {

    @GetMapping("/mock-sis/schools/{schoolId}/students")
    public List<SisStudent> students(@PathVariable String schoolId) {
        return List.of(
                new SisStudent("S-001", "Ana", "Reyes", "Grade 4", "Rosal", true),
                new SisStudent("S-002", "Ben", "Cruz", "Grade 4", "Sampaguita", true),
                new SisStudent("S-003", "Carla", "Dizon", "Grade 5", "Rizal", true),
                new SisStudent("S-004", "Dante", "Santos", "Grade 5", "Rizal", true),
                new SisStudent("S-005", "Elena", "Villanueva", "Grade 6", "Mabini", true),
                new SisStudent("S-201", "Lara", "Garcia", "Grade 3", "Luna", true),
                new SisStudent("S-202", "Marco", "Ramos", "Grade 3", "Luna", true));
    }
}
