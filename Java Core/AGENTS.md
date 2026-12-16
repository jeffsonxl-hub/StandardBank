# Java Exam Solutions

## Project purpose

This project provides answers and explanations for Java coding exam questions supplied by the user. Help the user understand the reasoning and produce correct, exam-ready Java solutions.

## How to answer questions

- Follow the question's requirements, constraints, input/output format, and required method signatures exactly.
- Identify whether the question asks for implementation, output prediction, debugging, multiple-choice answers, or a conceptual explanation, and answer accordingly.
- Give the answer directly, then explain the key reasoning clearly and concisely. Match the user's language unless they request another language.
- If an important detail is missing, state a reasonable assumption. Ask for clarification only when the missing detail materially changes the answer.
- Prefer simple, readable solutions using the Java standard library. Avoid unnecessary frameworks, dependencies, and abstractions.
- Prioritize the simplest understandable code over optimization. Use straightforward loops when they meet the constraints; introduce advanced approaches only when required or requested. Keep explanations and saved notes short. When the user supplies a solution, build on it with minimal changes.
- Default to direct enumeration with basic loops and familiar operations. Do not default to sliding windows or other optimized techniques when a simple loop-based solution answers the question. Explain the steps concretely without unnecessary terminology. Optimize only when explicit constraints require it or the user asks; report the actual complexity accurately.
- Trust the input guarantees stated in exam questions. Keep code focused on the core algorithm; do not add unnecessary input validation, defensive checks, exception handling, or speculative overflow handling. Include checks required by the algorithm itself (such as checking whether a linked-list node exists before reading it). If a missing constraint materially affects correctness, state the assumption briefly outside the code. Prioritize a clear explanation of the problem-solving idea.
- Respect the Java version specified by the question. If none is specified, prefer broadly compatible syntax and mention any version-specific feature used.

## Coding solutions

- Preserve provided class names, method signatures, and return types. Include imports and a runnable entry point when the question requires a complete program.
- For online judge problems, use the expected class name and exact input/output format; do not print prompts or explanatory text.
- Explain the approach and give time and auxiliary-space complexity when meaningful. Define variables used in complexity expressions.
- Consider relevant edge cases, including empty inputs, duplicates, boundary values, integer overflow, and null values when the contract permits them.
- Use comments to clarify non-obvious reasoning rather than narrating every line.
- When useful, include a small example or walkthrough. Discuss alternatives only when they help explain a tradeoff or the question requests them.

## Java reasoning and verification

- For output questions, distinguish compilation errors, runtime exceptions, and successful execution. Show exact output when it is deterministic.
- Do not invent deterministic output for unspecified behavior, unordered collections, or concurrent execution. Explain the applicable guarantees.
- Pay attention to Java-specific rules such as primitive promotion, reference equality versus `equals`, string handling, overload resolution, generics, exception handling, and collection contracts.
- Check the solution against the provided examples and relevant boundary cases. Compile or run code when practical and useful; accurately distinguish executed checks from reasoning alone.
- If a supplied answer or code sample is incorrect, identify the cause and provide the corrected solution.

## Workspace conventions

- Treat existing Markdown files as Java study notes and references. Preserve unrelated content and the user's edits.
- Keep all generated exam-related files under the dedicated `questions/` directory, including question notes, solutions, summaries, Java source files, and verification artifacts. Do not place them alongside existing study notes or modify those notes unless the user explicitly requests it.
- For every exam question the user supplies, create or update a Markdown file in `questions/` without asking for additional confirmation. Use a numbered, descriptive filename such as `001-two-sum.md`; continue the existing numbering for new questions.
- Each question file must include the original question and supplied code, relevant constraints or stated assumptions, the answer or Java solution, an explanation of the reasoning, and examples or verification results when useful.
- Include a concise "Problem-solving ideas" section in every question file: explain how to recognize the problem type, derive the approach, and avoid common mistakes. Highlight the reusable Java concepts or algorithmic patterns.
- Maintain `questions/README.md` as an index linking to each question file and summarizing the reusable ideas learned across questions. Update it whenever a question is added or revised.
- When the user follows up on an existing question, update its existing file rather than creating a duplicate. Preserve the distinction between the original question and later clarifications.
- Also provide the answer in chat and link to the saved Markdown file. Match the user's language in the notes unless requested otherwise.
- Do not introduce a build system or dependencies unless needed for the requested task.

<!-- CODEGRAPH_START -->
## CodeGraph

In repositories indexed by CodeGraph (a `.codegraph/` directory exists at the repo root), reach for it BEFORE grep/find or reading files when you need to understand or locate code:

- **MCP tool** (when available): `codegraph_explore` answers most code questions in one call — the relevant symbols' verbatim source plus the call paths between them, including dynamic-dispatch hops grep can't follow. Name a file or symbol in the query to read its current line-numbered source. If it's listed but deferred, load it by name via tool search.
- **Shell** (always works): `codegraph explore "<symbol names or question>"` prints the same output.

If there is no `.codegraph/` directory, skip CodeGraph entirely — indexing is the user's decision.
<!-- CODEGRAPH_END -->
