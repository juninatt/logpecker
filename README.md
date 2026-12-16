# logpecker

A command-line tool that follows a live log file and lets an AI model point
out the lines that look odd, based on instructions you write in plain text.
It uses the Anthropic API.

> **Status:** early development. Nothing is usable yet.

## Development

Requires Java 25 or later. Maven is not needed: the wrapper downloads it.

```
./mvnw verify
```

`verify` compiles with Error Prone and warnings as errors, runs the tests,
and checks formatting (Spotless with google-java-format), test coverage
(JaCoCo) and bugs and security problems (SpotBugs with FindSecBugs).
Format the code with `./mvnw spotless:apply`.

## License

[MIT](LICENSE)
