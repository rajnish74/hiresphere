package com.hiresphere.interviewroom;

import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.interviewroom.controller.CodeExecutionController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodeExecutionSecurityTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "System.out.println(System.getenv(\"JWT_SECRET\"));",
            "new ProcessBuilder(\"cat\", \"/etc/passwd\").start();",
            "Runtime.getRuntime().exec(\"env\");",
            "import os\nprint(os.environ)",
            "import subprocess\nsubprocess.run(['id'])",
            "open('/proc/self/environ').read()",
            "import socket\nsocket.create_connection(('169.254.169.254', 80))"
    })
    void shouldBlockDangerousEnvShellAndNetworkCalls(String maliciousCode) {
        assertThatThrownBy(() -> CodeExecutionController.validateCodeSafety(maliciousCode))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldAllowSafeInterviewAlgorithms() {
        String javaCode = """
                public class Main {
                    public static void main(String[] args) {
                        System.out.println("Hello HireSphere");
                    }
                }
                """;
        String pythonCode = """
                def two_sum(nums, target):
                    seen = {}
                    for i, n in enumerate(nums):
                        if target - n in seen:
                            return [seen[target - n], i]
                        seen[n] = i
                print(two_sum([2, 7, 11, 15], 9))
                """;

        assertThatCode(() -> CodeExecutionController.validateCodeSafety(javaCode)).doesNotThrowAnyException();
        assertThatCode(() -> CodeExecutionController.validateCodeSafety(pythonCode)).doesNotThrowAnyException();
    }
}