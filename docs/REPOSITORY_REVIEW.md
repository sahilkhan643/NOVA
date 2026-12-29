# Repository review

The review covered `main` and the 11 remote Dependabot branches present at review time. Each Dependabot branch was one commit ahead of `main`, with no commits behind it. No branches were deleted.

| Dependabot proposal | Review note |
| --- | --- |
| JaCoCo Maven plugin | Independent build-tool update |
| Springdoc WebMVC UI | Independent documentation dependency update |
| Spring Boot parent | Review with the backend dependency set |
| AWS SDK BOM | Review with storage integration tests |
| Angular build | Review together with the Angular compiler and forms proposals |
| Angular compiler CLI | Overlaps the Angular build and forms proposals |
| Angular forms | Overlaps the Angular build and compiler proposals |
| Playwright test | Review with browser tests |
| Vite | Review with the frontend toolchain |
| FastAPI | Review with AI service tests |
| Uvicorn | Review with AI service startup tests |

The three Angular proposals are candidates for consolidation. The other proposals are independent updates and can be closed if intentionally declined. None were merged or deleted as part of this review. Branch status can change as Dependabot updates its proposals.

Generated `output/` files are ignored. Selected existing screenshots used by the README live in `docs/screenshots/`. Removing generated files from Git tracking leaves local copies untouched.
