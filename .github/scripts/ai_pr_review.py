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
    if response.get("output_text"):
        return response["output_text"]

    parts = []
    for item in response.get("output", []):
        for content in item.get("content", []):
            if content.get("type") in {"output_text", "text"} and content.get("text"):
                parts.append(content["text"])

    return "\n".join(parts).strip()


def call_openai(prompt):
    api_key = os.getenv("OPENAI_API_KEY")
    model = os.getenv("OPENAI_MODEL", "gpt-5.2")

    if not api_key:
        write_review(
            """
            ## AI Quality Review

            A revisao por IA foi configurada, mas ainda nao executou porque o secret `OPENAI_API_KEY` nao esta disponivel para este workflow.

            ### Proximo passo
            Configure `OPENAI_API_KEY` em `Settings > Secrets and variables > Actions > Repository secrets`.

            Opcionalmente, configure `OPENAI_MODEL` em `Settings > Secrets and variables > Actions > Variables`. Se nao for definido, o workflow usara `gpt-5.2`.
            """
        )
        return

    payload = {
        "model": model,
        "store": False,
        "max_output_tokens": 4000,
        "instructions": textwrap.dedent(
            """
            You are a senior QA engineer and software quality reviewer.
            Review the pull request using the complete context provided.

            Respond in Brazilian Portuguese with concise, actionable Markdown.
            Do not invent changed behavior that is not supported by the diff.
            Prefer concrete observations tied to files, tests, risks, and business behavior.

            Required structure:
            ## AI Quality Review
            ### Resumo tecnico
            ### Riscos de qualidade
            ### Avaliacao dos testes
            ### Plano de execucao de testes
            ### Sugestoes objetivas

            For the test plan, include unit, integration/API, regression, and exploratory scenarios when relevant.
            Classify risks as Alto, Medio, Baixo, or Nenhum risco relevante.
            """
        ).strip(),
        "input": prompt,
    }

    request = urllib.request.Request(
        "https://api.openai.com/v1/responses",
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "Authorization": f"Bearer {api_key}",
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
    call_openai(build_prompt())
