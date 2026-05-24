#!/usr/bin/env python3

import json
import os
import pathlib
import textwrap
import urllib.error
import urllib.request


ROOT = pathlib.Path.cwd()
OUTPUT_PATH = ROOT / "ai-review.md"
MARKER = "<!-- ai-pr-quality-review -->"


def read_text(path, limit=20000):
    file_path = ROOT / path
    if not file_path.exists():
        return ""

    text = file_path.read_text(encoding="utf-8", errors="replace")
    if len(text) <= limit:
        return text

    return text[:limit] + f"\n\n[content truncated at {limit} characters]\n"


def collect_project_snapshot(limit=120000):
    files = []
    project_files = read_text("project-files.txt", limit=100000).splitlines()

    for file_name in project_files:
        if not file_name.endswith((".java", ".gradle", ".properties", ".yml", ".yaml")):
            continue

        content = read_text(file_name, limit=12000)
        if content:
            files.append(f"### {file_name}\n```text\n{content}\n```")

    snapshot = "\n\n".join(files)
    if len(snapshot) <= limit:
        return snapshot

    return snapshot[:limit] + f"\n\n[project snapshot truncated at {limit} characters]\n"


def write_review(content):
    body = textwrap.dedent(content).strip()
    OUTPUT_PATH.write_text(f"{MARKER}\n{body}\n", encoding="utf-8")


def build_prompt():
    test_exit_code = read_text("gradle-test-exit-code.txt", limit=100).strip()
    test_output = read_text("gradle-test-output.txt", limit=30000)

    return textwrap.dedent(
        f"""
        Repository context:
        - Project: Java 21, Spring Boot, Gradle
        - Main CI command: ./gradlew clean test
        - Pull request base: {os.getenv("BASE_REF", "")}
        - Pull request head: {os.getenv("HEAD_REF", "")}
        - Pull request title: {os.getenv("PR_TITLE", "")}
        - Pull request body:
        {os.getenv("PR_BODY", "")}

        Gradle test exit code:
        {test_exit_code}

        Gradle test output:
        ```text
        {test_output}
        ```

        Changed files:
        ```text
        {read_text("changed-files.txt", limit=10000)}
        ```

        Pull request diff:
        ```diff
        {read_text("pr.diff", limit=70000)}
        ```

        Project snapshot:
        {collect_project_snapshot()}
        """
    ).strip()


def extract_output_text(response):
    # Anthropic retorna: {"content": [{"type": "text", "text": "..."}]}
    parts = []
    for block in response.get("content", []):
        if block.get("type") == "text" and block.get("text"):
            parts.append(block["text"])
    return "\n".join(parts).strip()


def call_claude(prompt):
    api_key = os.getenv("ANTHROPIC_API_KEY", "").strip()
    # Modelo configurável via variável, com fallback para claude-sonnet-4-5
    model = os.getenv("ANTHROPIC_MODEL", "claude-sonnet-4-5-20251001").strip()

    if not api_key:
        write_review(
            """
            ## AI Quality Review

            A revisao por IA foi configurada, mas ainda nao executou porque o secret `ANTHROPIC_API_KEY` nao esta disponivel para este workflow.

            ### Proximo passo
            Configure `ANTHROPIC_API_KEY` em `Settings > Secrets and variables > Actions > Repository secrets`.

            Opcionalmente, configure `ANTHROPIC_MODEL` em `Settings > Secrets and variables > Actions > Variables`. Se nao for definido, o workflow usara `claude-sonnet-4-5-20251001`.
            """
        )
        return

    system_prompt = textwrap.dedent(
        """
        You are a senior QA engineer and software quality reviewer with deep expertise in
        Java, Spring Boot, REST APIs, and automated testing (JUnit 5, Mockito, Testcontainers,
        REST-assured). Your role is to critically evaluate pull requests from a quality
        assurance perspective — not just code style, but testability, correctness, risk, and
        maintainability.

        Review the pull request using ALL of the context provided: the diff, the full test
        output, the list of changed files, and the project snapshot. Base every observation
        strictly on what is present in the provided context. Do not invent behavior that is
        not supported by the diff or the code.

        Respond entirely in Brazilian Portuguese using concise, actionable Markdown.

        ---

        Required output structure (use exactly these headings):

        ## AI Quality Review

        ### Resumo tecnico
        Summarize what this PR actually changes in 3–5 sentences. Focus on behavior, not
        file names. Mention which layers are affected (controller, service, repository,
        config, CI, tests).

        ### Riscos de qualidade
        List every quality risk you identify. For each risk, state:
        - The specific file and location (class, method, or config key) where it originates.
        - Why it is a risk (correctness, security, data integrity, contract breakage, etc.).
        - Classify its severity: **Alto**, **Medio**, **Baixo**, or **Nenhum risco relevante**.

        Focus on: missing or incorrect validations, unhandled edge cases, error responses
        returning the wrong HTTP status, exposed secrets or credentials, untested code paths,
        tight coupling between layers (e.g. JPA entity used as API DTO), missing CI steps
        that were configured but never executed (e.g. pitest defined in build.gradle but
        absent from the workflow), and any regression risk from the changed code.

        ### Avaliacao dos testes
        Evaluate the quality and completeness of the tests included in this PR:
        - Which scenarios are covered (happy path, negative, edge cases)?
        - Which important scenarios are missing?
        - Are the tests well-structured, readable, and maintainable?
        - Do the unit tests properly isolate the unit under test (correct use of mocks)?
        - Do the integration tests reflect realistic production behavior?
        - If the Gradle test output shows failures or errors, describe them precisely.
        - State the overall test coverage impression: Boa, Parcial, or Insuficiente.

        ### Plano de execucao de testes
        Provide a concrete, prioritized test plan specific to this PR. Organize it into:

        **Testes unitarios** — classes/methods that must be unit-tested, including cases
        not yet covered.

        **Testes de integracao / API** — HTTP scenarios to validate via REST-assured or
        similar, including expected status codes and response bodies.

        **Testes de regressao** — existing behavior that could be broken by this PR and
        must be re-validated.

        **Testes exploratórios** — manual or ad-hoc scenarios worth investigating given
        the nature of the changes.

        ### Sugestoes objetivas
        List concrete, actionable improvements the author should consider. Each suggestion
        must reference the specific file and explain the benefit. Keep it practical — no
        generic advice. Examples: replace RuntimeException with a mapped custom exception,
        add @Valid + Bean Validation annotations, extract DTO from JPA entity, add pitest
        step to ci.yml, move credentials to environment variables.
        """
    ).strip()

    payload = {
        "model": model,
        "max_tokens": 4000,
        "system": system_prompt,
        "messages": [
            {"role": "user", "content": prompt}
        ],
    }

    request = urllib.request.Request(
        "https://api.anthropic.com/v1/messages",
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "x-api-key": api_key,
            "anthropic-version": "2023-06-01",
            "Content-Type": "application/json",
        },
        method="POST",
    )

    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            body = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        error_body = error.read().decode("utf-8", errors="replace")
        write_review(
            f"""
            ## AI Quality Review

            A chamada para o LLM falhou com HTTP {error.code}.

            ```text
            {error_body[:4000]}
            ```
            """
        )
        return
    except Exception as error:
        write_review(
            f"""
            ## AI Quality Review

            A chamada para o LLM falhou antes de gerar a analise.

            ```text
            {error}
            ```
            """
        )
        return

    review = extract_output_text(body)
    if not review:
        review = "## AI Quality Review\n\nO modelo respondeu sem texto analisavel."

    write_review(review)


if __name__ == "__main__":
    call_claude(build_prompt())