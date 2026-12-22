package com.hiresphere.interviewroom.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/v1/interview-rooms")
@PreAuthorize("isAuthenticated()")
public class CodeExecutionController {

    private static final long TIMEOUT_SECONDS = 5;
    private static final int MAX_OUTPUT_BYTES = 16 * 1024;
    private static final String SAFE_PATH = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin";

    @Value("${app.code-runner.mode:local}")
    private String mode = "local";

    @Value("${app.code-runner.remote-url:}")
    private String remoteUrl = "";

    private volatile RestClient remoteClient;

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("\\bProcessBuilder\\b"),
            Pattern.compile("\\bRuntime\\.getRuntime\\b"),
            Pattern.compile("\\bSystem\\.getenv\\b"),
            Pattern.compile("\\bjava\\.net\\."),
            Pattern.compile("/proc/"),
            Pattern.compile("/etc/"),
            Pattern.compile("/sys/"),
            Pattern.compile("/dev/"),
            Pattern.compile("\\bsubprocess\\b"),
            Pattern.compile("\\bos\\.(system|popen|exec|spawn|environ|getenv)\\b"),
            Pattern.compile("\\b(socket|urllib|http\\.client|ctypes|shutil|multiprocessing)\\b"),
            Pattern.compile("\\b__import__\\b"),
            Pattern.compile("\\b(importlib|builtins|pathlib|pickle|marshal)\\b"),
            Pattern.compile("\\b__(builtins|subclasses|globals|bases|mro|loader|code|closure)__\\b"),
            Pattern.compile("(?<![.\\w])(eval|exec|compile|open|getattr|setattr|delattr|globals|vars)\\s*\\("),
            Pattern.compile("\\bos\\.(?!path\\b)[A-Za-z_]+"),
            Pattern.compile("\\bfrom\\s+os\\s+import\\b(?!\\s+path\\b)"),
            Pattern.compile("\\bsys\\.(modules|_getframe)\\b"),
            Pattern.compile("\\bjava\\.nio\\.file\\b"),
            Pattern.compile("\\bjava\\.io\\.(File\\w*|RandomAccessFile|ObjectInputStream)\\b"),
            Pattern.compile("\\bnew\\s+File\\s*\\("),
            Pattern.compile("\\b(Files|Paths)\\."),
            Pattern.compile("\\bClass\\.forName\\b"),
            Pattern.compile("\\bjava\\.lang\\.(reflect|invoke)\\b"),
            Pattern.compile("\\b(ClassLoader|MethodHandles?|Unsafe)\\b"),
            Pattern.compile("\\b(javax\\.script|sun\\.|jdk\\.)"),
            Pattern.compile("\\bSystem\\.(getProperties|getProperty|setProperty|load|loadLibrary|setSecurityManager|console)\\b")
    );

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
        String effectiveMode = mode == null ? "disabled" : mode.trim().toLowerCase(Locale.ROOT);
        if ("disabled".equals(effectiveMode)) {
            throw new BadRequestException("Code execution is disabled on this server.");
        }

        String lang = req.language().trim().toLowerCase(Locale.ROOT);
        validateCodeSafety(req.code());

        if ("remote".equals(effectiveMode)) {
            return executeRemote(lang, req);
        }
        if (!"local".equals(effectiveMode)) {
            throw new BadRequestException("Code execution is not configured on this server.");
        }

        long start = System.currentTimeMillis();
        Path workDir = null;

        try {
            workDir = Files.createTempDirectory("hs-code-");

            if ("python".equals(lang) || "py".equals(lang)) {
                Path file = workDir.resolve("main.py");
                Files.writeString(file, req.code(), StandardCharsets.UTF_8);
                ProcResult res = runProcess(workDir, withResourceLimits(List.of("python3", "-I", "main.py"), true), req.stdin());
                long elapsed = System.currentTimeMillis() - start;
                return ApiResponse.ok("Executed",
                        new ExecuteCodeResponse("python", res.stdout(), res.stderr(), res.exitCode(), elapsed));
            }

            if ("java".equals(lang)) {
                Path file = workDir.resolve("Main.java");
                Files.writeString(file, req.code(), StandardCharsets.UTF_8);

                ProcResult compile = runProcess(workDir, withResourceLimits(List.of("javac", "Main.java"), false), null);
                if (compile.exitCode() != 0) {
                    long elapsed = System.currentTimeMillis() - start;
                    return ApiResponse.ok("Compilation error",
                            new ExecuteCodeResponse("java", compile.stdout(), compile.stderr(), compile.exitCode(), elapsed));
                }

                ProcResult run = runProcess(workDir, withResourceLimits(List.of(
                        "java",
                        "-Xmx64m",
                        "-XX:+UseSerialGC",
                        "-Djava.io.tmpdir=" + workDir.toAbsolutePath(),
                        "Main"
                ), false), req.stdin());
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

    public static void validateCodeSafety(String code) {
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(code).find()) {
                throw new BadRequestException("Code uses restricted system, environment, or network APIs.");
            }
        }
    }

    static List<String> withResourceLimits(List<String> cmd, boolean limitAddressSpace) {
        String script = "ulimit -t 8 2>/dev/null; ulimit -f 4096 2>/dev/null;"
                + (limitAddressSpace ? " ulimit -v 786432 2>/dev/null;" : "")
                + " exec \"$@\"";
        List<String> wrapped = new ArrayList<>(List.of("/bin/sh", "-c", script, "sh"));
        wrapped.addAll(cmd);
        return wrapped;
    }

    private ApiResponse<ExecuteCodeResponse> executeRemote(String lang, ExecuteCodeRequest req) {
        boolean python = "python".equals(lang) || "py".equals(lang);
        boolean java = "java".equals(lang);
        if (!python && !java) {
            throw new BadRequestException("Server runner supports Java and Python (JavaScript runs locally in browser)");
        }
        if (remoteUrl == null || remoteUrl.isBlank()) {
            throw new BadRequestException("Code execution is not configured on this server.");
        }

        long start = System.currentTimeMillis();
        Map<String, Object> file = new LinkedHashMap<>();
        file.put("name", python ? "main.py" : "Main.java");
        file.put("content", req.code());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("language", python ? "python" : "java");
        payload.put("version", "*");
        payload.put("files", List.of(file));
        payload.put("stdin", req.stdin() == null ? "" : req.stdin());
        payload.put("compile_timeout", 10000);
        payload.put("run_timeout", (int) (TIMEOUT_SECONDS * 1000));

        String outLang = python ? "python" : "java";
        try {
            Map<String, Object> body = remoteClient().post()
                    .uri(remoteUrl.trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            long elapsed = System.currentTimeMillis() - start;
            if (body == null) {
                return ApiResponse.ok("Execution error",
                        new ExecuteCodeResponse(outLang, "", "Runner returned an empty response.", 1, elapsed));
            }

            Map<String, Object> compile = asMap(body.get("compile"));
            if (compile != null && toInt(compile.get("code"), 0) != 0) {
                return ApiResponse.ok("Compilation error", new ExecuteCodeResponse(outLang,
                        cap(str(compile.get("stdout"))), cap(str(compile.get("stderr"))),
                        toInt(compile.get("code"), 1), elapsed));
            }
            Map<String, Object> run = asMap(body.get("run"));
            if (run == null) {
                return ApiResponse.ok("Execution error",
                        new ExecuteCodeResponse(outLang, "", "Runner response was not understood.", 1, elapsed));
            }
            return ApiResponse.ok("Executed", new ExecuteCodeResponse(outLang,
                    cap(str(run.get("stdout"))), cap(str(run.get("stderr"))), toInt(run.get("code"), 1), elapsed));
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            return ApiResponse.ok("Execution error",
                    new ExecuteCodeResponse(outLang, "", "Code runner is unavailable right now.", 1, elapsed));
        }
    }

    private RestClient remoteClient() {
        RestClient c = remoteClient;
        if (c == null) {
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
            factory.setReadTimeout(Duration.ofSeconds(25));
            c = RestClient.builder().requestFactory(factory).build();
            remoteClient = c;
        }
        return c;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static int toInt(Object o, int fallback) {
        return o instanceof Number n ? n.intValue() : fallback;
    }

    private static String cap(String s) {
        if (s == null) return "";
        return s.length() <= MAX_OUTPUT_BYTES ? s : s.substring(0, MAX_OUTPUT_BYTES) + "\n... [output truncated]";
    }

    private record ProcResult(String stdout, String stderr, int exitCode) {}

    private ProcResult runProcess(Path workDir, List<String> cmd, String stdin)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(workDir.toFile());

        // Strip ALL inherited container environment variables (JWT_SECRET, DB passwords, API keys)
        Map<String, String> env = pb.environment();
        env.clear();
        env.put("PATH", SAFE_PATH);
        env.put("HOME", workDir.toAbsolutePath().toString());
        env.put("TMPDIR", workDir.toAbsolutePath().toString());
        env.put("LANG", "C.UTF-8");

        Process proc = pb.start();

        CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readCappedQuietly(proc.getInputStream()));
        CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readCappedQuietly(proc.getErrorStream()));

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

        String stdout = stdoutFuture.join();
        String stderr = stderrFuture.join();
        return new ProcResult(stdout, stderr, proc.exitValue());
    }

    private String readCappedQuietly(InputStream in) {
        try (in) {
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
        } catch (IOException e) {
            return "";
        }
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