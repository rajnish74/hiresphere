package com.hiresphere.interviewroom;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/v1/interview-rooms")
@PreAuthorize("isAuthenticated()")
public class CodeExecutionController {

    private static final long TIMEOUT_SECONDS = 5;
    private static final int MAX_OUTPUT_BYTES = 16 * 1024;

    public record ExecuteCodeRequest(
            @NotBlank String language,
            @NotBlank @Size(max = 15000) String code,
            @Size(max = 2000) String stdin
    ) {}

    public record ExecuteCodeResponse(
            String language,
            String stdout,
            String stderr,
            int exitCode,
            long durationMs
    ) {}

    @PostMapping("/execute-code")
    @RateLimit(RateLimitPolicy.CODE_EXEC)
    public ApiResponse<ExecuteCodeResponse> execute(@Valid @RequestBody ExecuteCodeRequest req) {
        String lang = req.language().trim().toLowerCase();
        long start = System.currentTimeMillis();
        Path workDir = null;

        try {
            workDir = Files.createTempDirectory("hs-code-");

            if ("python".equals(lang) || "py".equals(lang)) {
                Path file = workDir.resolve("main.py");
                Files.writeString(file, req.code(), StandardCharsets.UTF_8);
                ProcResult res = runProcess(workDir, List.of("python3", "main.py"), req.stdin());
                long elapsed = System.currentTimeMillis() - start;
                return ApiResponse.ok("Executed",
                        new ExecuteCodeResponse("python", res.stdout(), res.stderr(), res.exitCode(), elapsed));
            }

            if ("java".equals(lang)) {
                Path file = workDir.resolve("Main.java");
                Files.writeString(file, req.code(), StandardCharsets.UTF_8);

                ProcResult compile = runProcess(workDir, List.of("javac", "Main.java"), null);
                if (compile.exitCode() != 0) {
                    long elapsed = System.currentTimeMillis() - start;
                    return ApiResponse.ok("Compilation error",
                            new ExecuteCodeResponse("java", compile.stdout(), compile.stderr(), compile.exitCode(), elapsed));
                }

                ProcResult run = runProcess(workDir, List.of("java", "-Xmx128m", "Main"), req.stdin());
                long elapsed = System.currentTimeMillis() - start;
                return ApiResponse.ok("Executed",
                        new ExecuteCodeResponse("java", run.stdout(), run.stderr(), run.exitCode(), elapsed));
            }

            throw new BadRequestException("Server runner supports Java and Python (JavaScript runs locally in browser)");
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            return ApiResponse.ok("Execution error",
                    new ExecuteCodeResponse(lang, "", "Execution failed: " + e.getMessage(), 1, elapsed));
        } finally {
            deleteQuietly(workDir);
        }
    }

    private record ProcResult(String stdout, String stderr, int exitCode) {}

    private ProcResult runProcess(Path workDir, List<String> cmd, String stdin)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(workDir.toFile());
        Process proc = pb.start();

        if (stdin != null && !stdin.isEmpty()) {
            try (var os = proc.getOutputStream()) {
                os.write(stdin.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
        } else {
            proc.getOutputStream().close();
        }

        boolean finished = proc.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!finished) {
            proc.destroyForcibly();
            return new ProcResult("", "Execution timed out after " + TIMEOUT_SECONDS + " seconds.", 124);
        }

        String stdout = readCapped(proc.getInputStream());
        String stderr = readCapped(proc.getErrorStream());
        return new ProcResult(stdout, stderr, proc.exitValue());
    }

    private String readCapped(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            int remaining = MAX_OUTPUT_BYTES - total;
            if (remaining <= 0) {
                out.write("\n... [output truncated]".getBytes(StandardCharsets.UTF_8));
                break;
            }
            out.write(buf, 0, Math.min(n, remaining));
            total += Math.min(n, remaining);
        }
        return out.toString(StandardCharsets.UTF_8);
    }

    private void deleteQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // ignore
                }
            });
        } catch (IOException ignored) {
            // ignore
        }
    }
}