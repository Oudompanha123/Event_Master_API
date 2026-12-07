
# EventMaster

> [!NOTE]
>  1. JDK 21 required for all installation methods
>  2. A PostgreSQL database. Copy `.env.example` to `.env` and set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` for your server.
      
## Getting started

## Running the tests
The tests start a throwaway PostgreSQL with Testcontainers, so **Docker must be running**:

```powershell
.\mvnw.cmd test
```

The schema comes from `src/main/resources/script/scheme.sql`, and the database is thrown away
when the run finishes - nothing touches your real data.

Without Docker you can still run the context check on in-memory H2, which skips everything
that executes SQL:

```powershell
.\mvnw.cmd test -DexcludedGroups=db
```

Jenkins runs the full suite in the `Test` stage, before the image is built, so a failing test
stops the deploy.

## Local CI
`git push` runs the local CI first and stops the push if a check fails. Enable it once per
checkout by running `bash scripts/ci.sh`, which sets `git config core.hooksPath .githooks`.

| Check | Notes |
| --- | --- |
| Compile | Main and test code. |
| Tests | With Docker running, all tests, the same as the Jenkins `Test` stage. Without Docker, the unit tests only, with a warning that the database tests were skipped. |
| Package jar | The same `mvn package` the Dockerfile runs. |
| Schema validation (`--schema`) | Boots the jar on a random port against the database in `.env` with `ddl-auto=validate`. It fails if an entity no longer matches a table. |
| Docker image (`--docker`) | The same image the pipeline's `Docker Build` stage builds. |

```bash
bash scripts/ci.sh                    # compile, tests, package
bash scripts/ci.sh --schema --docker  # also schema validation and the Docker image
CI_QUICK=1 git push                   # push with compile + unit tests only
```

## CI/CD

Jenkins and SonarQube are themselves containers, in a shared `cicd` compose stack that also
runs the PostgreSQL that SonarQube stores its analyses in. The stack lives in the portfolio
repo under `devops/` (`docker compose up -d` from there); it is shared with that project, so
it is referenced rather than duplicated here.

| Service   | URL                     | Notes                                                  |
|-----------|-------------------------|--------------------------------------------------------|
| Jenkins   | <http://localhost:8090> | 8080 is already taken on this host                     |
| SonarQube | <http://localhost:9000> | Community Build, reachable from Jenkins as `sonarqube` |

### What a build does

| Stage                | What it does                                                               |
|----------------------|----------------------------------------------------------------------------|
| `Test`               | Full suite against a Testcontainers PostgreSQL, plus a JaCoCo coverage report |
| `SonarQube Analysis` | `mvn sonar:sonar`, which uploads the sources and imports `jacoco.xml`        |
| `Quality Gate`       | Waits for SonarQube to finish, then fails the build if the gate is not `OK`   |
| `Docker Build`       | Builds `event-master:<build number>` and `:latest`                           |
| `Deploy`             | `docker stack deploy` of `stack.yml` onto the Swarm                          |
| `Health Check`       | Waits for `1/1` replicas, then requires HTTP 200 from the published port      |

So a new issue that trips the quality gate stops the pipeline *before* anything is built or
deployed, the same way a failing test does.

Which stages run depends on the branch, following GitFlow:

| Branch       | Test | Analysis + Gate | Build + Deploy |
|--------------|------|-----------------|----------------|
| `main`       | yes  | yes             | **yes**        |
| `develop`    | yes  | yes             | no             |
| `feature/*`  | yes  | no              | no             |
| `release/*`  | yes  | no              | no             |
| `hotfix/*`   | yes  | no              | no             |

Only `main` deploys, so nothing reaches the Swarm without having passed the gate first.
Analysis is limited to `main` and `develop` because SonarQube Community Build has no
branch analysis - every scan of a given project key overwrites the last, so scanning
short-lived branches into the same project would make the dashboard meaningless.

## GitFlow

| Branch      | Purpose                                                | Cut from  | Merges into        |
|-------------|--------------------------------------------------------|-----------|--------------------|
| `main`      | Released code; every commit is deployed                 | -         | -                  |
| `develop`   | Integration branch; the default target for new work     | `main`    | `release/*`        |
| `feature/*` | One change in progress                                  | `develop` | `develop`          |
| `release/*` | Stabilising a version: fixes only, no new features      | `develop` | `main` + `develop` |
| `hotfix/*`  | Urgent production fix that cannot wait for a release    | `main`    | `main` + `develop` |

```bash
# a feature
git switch develop && git switch -c feature/attendee-export
#   ... commits ...
git switch develop && git merge --no-ff feature/attendee-export

# a release
git switch -c release/1.1.0 develop
#   ... fixes only ...
git switch main    && git merge --no-ff release/1.1.0 && git tag -a v1.1.0 -m "1.1.0"
git switch develop && git merge --no-ff release/1.1.0

# a hotfix
git switch -c hotfix/otp-expiry main
git switch main    && git merge --no-ff hotfix/otp-expiry && git tag -a v1.1.1 -m "1.1.1"
git switch develop && git merge --no-ff hotfix/otp-expiry
```

Merging a `release/*` or `hotfix/*` back into `develop` as well as `main` is the step that
is easy to skip and the reason fixes reappear two releases later.

## Docker Swarm

The API is deployed as a Swarm service, not a standalone container. `stack.yml` holds the
service definition and the pipeline applies it with:

```bash
IMAGE_TAG=<build number> docker stack deploy -c stack.yml --prune event-master
```

`docker stack deploy` substitutes every `${...}` in `stack.yml` from the environment of the
shell that runs it, which is how the Jenkins credentials reach the service without any
secret being written to a file. It does **not** read `.env`, so a manual deploy has to
export the values first.

Links to uploaded files (event posters, member pictures, organization logos) are stored as
paths (`/api/file/getFile?fileName=...`) and sent to clients as absolute URLs on
`FILE_PUBLIC_BASE_URL`, the address browsers use to reach the API. `stack.yml` defaults it to
`http://localhost:8899` (the published port); set it to the real public URL when the API sits
behind a domain or reverse proxy. Without it the host of each request is used, which breaks as
soon as the web app calls the API through a container-only name such as
`host.docker.internal`. Rows saved with an absolute URL by older builds are rewritten on the
way out, so they need no migration.

`update_config` is set to `order: start-first` with `failure_action: rollback`, so a
redeploy brings the new task up before retiring the old one and puts the previous task back
if the new image never serves. The uploads volume is declared `external` so that
`docker stack rm` cannot take uploaded images with it.

Useful commands:

```bash
docker stack services event-master      # replica counts
docker service ps event-master_api      # task history, including why one failed
docker service logs -f event-master_api # application log
docker stack rm event-master            # tear down (keeps the external volume)
```

> [!NOTE]
> This is a single-node Swarm. On a multi-node cluster the image has to come from a
> registry every node can pull - a locally built `event-master:<n>` tag only exists on the
> node that built it, and tasks scheduled elsewhere would fail to start.

### Why Maven runs in its own container

The Jenkins controller image ships JDK 17 and no Maven at all, while this project needs
JDK 21. Rather than rebuilding an image that is shared with another project, every Maven
step borrows the official `maven:3.9-eclipse-temurin-21` image through the Docker socket the
controller already mounts. The `mvn()` helper at the top of the `Jenkinsfile` documents each
flag that makes that work - in particular, Testcontainers has to be told to reach its
database at `host.docker.internal` rather than `localhost`, which is now a different container.

### One-time setup

1. **Job** - *New Item > Pipeline*, then *Pipeline script from SCM* > *Git*, this repository's
   URL, branch `*/main`, script path `Jenkinsfile`.
2. **Credentials** - *Manage Jenkins > Credentials*, two *Secret text* entries the `Deploy`
   stage reads: `db-password` and `mail-password`.
3. **SonarQube** - *Manage Jenkins > System > SonarQube servers* already defines a server
   named `SonarQube` at `http://sonarqube:9000` with the token credential `sonarqube-token`.
   The project key is `event-master`, set in `pom.xml`.

No webhook is configured from SonarQube back into Jenkins, so `Quality Gate` polls the
analysis task instead of using `waitForQualityGate`.

## Deploy on Render

[`render.yaml`](render.yaml) is a Render Blueprint for a Postgres database and this API, both on
the free plan in the Singapore region.

The web app ([Event_Master_Web](https://github.com/Oudompanha123/Event_Master_Web)) is hosted on
Vercel at <https://event-master-web-rouge.vercel.app>. On Vercel, set its `API_URL` to
`https://event-master-api.onrender.com/api/` (keep the trailing slash). The web app forwards
`/backend/*` requests to that address, so browsers never call the API directly and no CORS setup
is needed.

### First deploy

1. In the Render dashboard, choose *New > Blueprint* and connect this repository. Render reads
   `render.yaml` and lists the database and the API.
2. Render asks for `MAIL_PASSWORD`, the Gmail app password for the account that sends sign-up
   OTPs. `JWT_SECRET` is generated by Render. The database credentials are wired to the API
   automatically.
3. Choose *Apply*. The first builds take a few minutes. Hibernate doesn't create tables
   (`ddl-auto: none`), so the API comes up with an empty database.
4. Load the schema once. Open the database in Render, copy its *External Database URL*, and
   run this from the repository root:

   ```bash
   psql "<External Database URL>" -v ON_ERROR_STOP=1 \
     -f src/main/resources/script/scheme.sql \
     -f src/test/resources/db/test-schema-extra.sql
   ```

   Together the two files give exactly the schema of the live database. `test-schema-extra.sql`
   adds `member.status`, which `scheme.sql` never got.
5. Open the web app and register an admin.

If Render says the name `event-master-api` is taken, it adds a suffix to the API's URL. Update
`API_URL` on Vercel to the real URL and redeploy the web app.

### After that

Each push to `main` redeploys the service whose repository changed.

### Limits of the free plan

- **Sleep:** services sleep after 15 minutes without traffic. The first request after that
  takes about a minute.
- **Database expiry:** the free database expires 30 days after creation unless it's upgraded.
- **Uploads:** there's no persistent disk, so uploaded files (posters, pictures, logos) are lost
  on every redeploy or restart. Keep them by attaching a Render disk (paid plans) at
  `/src/main/resources`, or by moving uploads to object storage.

## API endpoint
### 1. Landing-page-controller
####  a. Search and filter:
> [/api/landing-page/search](http://34.124.203.109/swagger-ui/index.html#/landing-page-controller/searchEvent)
#### b. Get all event by categories:
> [/api/landing-page](http://34.124.203.109/swagger-ui/index.html#/landing-page-controller/getAllEventsByCategory)
#### c. Get detail event by event id:
> [/api/landing-page/{eventId}](http://34.124.203.109/swagger-ui/index.html#/landing-page-controller/getDetailEventByEventId)
#### d. Get form by event id:
> [/api/landing-page/form/{eventId}](http://34.124.203.109/swagger-ui/index.html#/landing-page-controller/getFormByEventId)

### 2. Auth-controller 
#### a. Register for admin:
> [/api/auth/admin-register](http://34.124.203.109/swagger-ui/index.html#/auth-controller/adminRegister)
-- after registrater as an admin, an organization will be created
#### b. Register for user:
> [/api/auth/user-register](http://34.124.203.109/swagger-ui/index.html#/auth-controller/userRegister)
#### c. Verify email by OTP code:
> [/api/auth/verify](http://34.124.203.109/swagger-ui/index.html#/auth-controller/verifyOTP)
#### d. Log in to dashboard:
> [/api/auth/login](http://34.124.203.109/swagger-ui/index.html#/auth-controller/authenticate)
#### e. Get organization by organization code:
> [/api/auth/org/{code}](http://34.124.203.109/swagger-ui/index.html#/auth-controller/getOrganizationByCode)
#### f. Resend OTP code to email:
> [/api/auth/resend](http://34.124.203.109/swagger-ui/index.html#/auth-controller/resendOTP)
#### g. Set new password:
> [/api/auth/set-new-password](http://34.124.203.109/swagger-ui/index.html#/auth-controller/forgetPassword)

### 3. Dashboard-controller
####  a. Get dashboard data:
> [/api/dashboards](http://34.124.203.109/swagger-ui/index.html#/dashboard-controller/getDashboardData)

### 4. Member-controller
####  a. Get all members:
> [/api/members](http://34.124.203.109/swagger-ui/index.html#/member-controller/getAllMembers)
#### b. Search by name:
> [/api/members/search](http://34.124.203.109/swagger-ui/index.html#/member-controller/searchMemberByName)
#### c. Change role:
> [/api/members/{memberId}](http://34.124.203.109/swagger-ui/index.html#/member-controller/updateMemberRole)
#### d. Delete member by id:
> [/api/members/{memberId}](http://34.124.203.109/swagger-ui/index.html#/member-controller/deleteMemberById)

### 5. Category-controller
####  a. Get all categories:
> [/api/categories](http://34.124.203.109/swagger-ui/index.html#/category-controller/getAllCategories)
#### b. Create new category:
> [/api/categories](http://34.124.203.109/swagger-ui/index.html#/category-controller/createCategory)
#### c. Update category by id:
> [/api/categories/{categoryId}](http://34.124.203.109/swagger-ui/index.html#/category-controller/updateCategory)
#### d. Delete category by id:
> [/api/categories/{categoryId}](http://34.124.203.109/swagger-ui/index.html#/category-controller/deleteCategory)

### 6. Event-controller
####  a. Get all events:
> [/api/events](http://34.124.203.109/swagger-ui/index.html#/event-controller/getAllEvents)
#### b. Get event by id:
> [/api/events/{eventId}](http://34.124.203.109/swagger-ui/index.html#/event-controller/getEventById)
#### c. Create new event:
> [/api/events](http://34.124.203.109/swagger-ui/index.html#/event-controller/createEvent)
#### d. Search and filter:
> [/api/events/search](http://34.124.203.109/swagger-ui/index.html#/event-controller/searchEvent_1)
#### e. Update status event by id:
> [/api/events/active/{eventId}](http://34.124.203.109/swagger-ui/index.html#/event-controller/updateActiveById)
#### f. Update registration form by event id:
> [/api/events/registration-form/{eventId}](http://34.124.203.109/swagger-ui/index.html#/event-controller/modifyRegistrationForm)
#### g. Update event by id:
> [/api/events/{eventId}](http://34.124.203.109/swagger-ui/index.html#/event-controller/updateEventById)
#### h. Delete event by id:
> [/api/events/{eventId}](http://34.124.203.109/swagger-ui/index.html#/event-controller/deleteEventById)
#### Example:
-- category name : Conferences
```
{
    "form" :[
              { "fieldType": "text,Name" },
              { "fieldType": "gender,Gender" },
              { "fieldType": "tel,Phone" },
              { "fieldType": "email,Email" },
              { "fieldType": "text,Company Name" },
              { "fieldType": "text,Title/Position" }
    ]
}

```
-- category name Marathons And Races

```
{ 
       "form" :[
                  { "fieldType": "text,Name" },
                  { "fieldType": "gender,Gender" },
                  { "fieldType": "tel,Phone" },
                  { "fieldType": "email,Email" },
                  { "fieldType": "text,Race Distance" },
                  { "fieldType": "date,Date of Birth" },
                  { "fieldType": "text,Emergency Contact Name" },
                  { "fieldType": "tel,Emergency Contact Phone" }
       ]
}

```
-- other categories
```
{  
    "form" :[
              { "fieldType": "text,Name" },
              { "fieldType": "tel,Phone"}
    ]
}

```

### 7. User-request-controller
####  a. Get all user requests:
> [/api/user-requests](http://34.124.203.109/swagger-ui/index.html#/user-request-controller/getAllUserRequest)
#### b. Update user request by id:
> [/api/user-requests/approve/{memberId}](http://34.124.203.109/swagger-ui/index.html#/user-request-controller/approveMember)
#### c. Delete user request by id:
> [/api/user-requests/reject/{memberId}](http://34.124.203.109/swagger-ui/index.html#/user-request-controller/rejectMember)

### 8. Asset-controller
####  a. Get all assets:
> [/api/assets](http://34.124.203.109/swagger-ui/index.html#/asset-controller/getAllAsset)
#### b. Get asset by id:
> [/api/assets/{assetId}](http://34.124.203.109/swagger-ui/index.html#/asset-controller/getAssetById)
#### c. Create new asset:
> [/api/assets/create](http://34.124.203.109/swagger-ui/index.html#/asset-controller/createAsset)
#### d. Search asset by name:
> [/api/assets/search](http://34.124.203.109/swagger-ui/index.html#/asset-controller/getAssetByName)
#### e. Update asset by id:
> [/api/assets/update/{assetId}](http://34.124.203.109/swagger-ui/index.html#/asset-controller/UpdateAsset)
#### f. Delete asset by id:
> [/api/assets/delete/{assetId}](http://34.124.203.109/swagger-ui/index.html#/asset-controller/deleteMemberById_1)

### 9. Agenda-controller
####  a. Get agenda by event id:
> [/api/agendas/{eventId}](http://34.124.203.109/swagger-ui/index.html#/agenda-controller/getAgendaByEventId)
#### b. Create agenda by event id:
> [/api/agendas/{eventId}](http://34.124.203.109/swagger-ui/index.html#/agenda-controller/createAgenda)
#### c. Update agenda by event id:
> [/api/agendas/{eventId}](http://34.124.203.109/swagger-ui/index.html#/agenda-controller/updateAgendaById)
#### d. Delete agenda by event id:
> [/api/agendas/{eventId}](http://34.124.203.109/swagger-ui/index.html#/agenda-controller/deleteAgendaByEventId)
##### Example:
```
{
    "data": {
        "agenda" : [
            {
                "startTime" : "3:00PM",
                "endTime" : "4:00PM",
                "topic": "Wake Up",
                "description": "Start your day with energy and enthusiasm."
            },
            {
                "startTime" : "4:00PM",
                "endTime" : "5:00PM",
                "topic": "Game&Activity",
                "description": "Fun game and activity booths all around food and drink on offer"
            },
            {
                "startTime" : "5:00PM",
                "endTime" : "7:00PM",
                "topic": "Presentation"
            }
        ]
    }
}
```

### 10. Attendee-controller
####  a. Get attendee by event id:
> [/api/attendees/{eventId}](http://34.124.203.109/swagger-ui/index.html#/attendee-controller/getAttendeesByEventId)
#### b. Create attendee:
> [/api/attendees/create](http://34.124.203.109/swagger-ui/index.html#/attendee-controller/createAttendee)
#### c. Search attendee by name:
> [/api/attendees/search](http://34.124.203.109/swagger-ui/index.html#/attendee-controller/searchAttendeeByNameOrPhone)
#### d. Delete attendee by id:
> [/api/attendees/search](http://34.124.203.109/swagger-ui/index.html#/attendee-controller/deleteAttendeeById)

### 11. Profile-controller
####  a. Get profile member:
> [/api/profiles](http://34.124.203.109/swagger-ui/index.html#/profile-controller/getProfile)
#### b. Get profile organization:
> [/api/profiles/organization](http://34.124.203.109/swagger-ui/index.html#/profile-controller/getOrganization)
#### c. Update profile by id:
> [/api/profiles/update-member/{memberId}](http://34.124.203.109/swagger-ui/index.html#/profile-controller/updateProfile)
#### d. Update profile organization by id:
> [/api/profiles/update-organization/{orgId}](http://34.124.203.109/swagger-ui/index.html#/profile-controller/updateOrganization)
#### e. Change password:
> [/api/profiles/change-password](http://34.124.203.109/swagger-ui/index.html#/profile-controller/changePassword)

### 12. Material-controller
####  a. Get all materials by event id:
> [/api/materials/getAll/{eventId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/getAllMaterials)
#### b. Get material by id:
> [/api/materials/{materialId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/getMaterialById)
#### c. Get count status:
> [/api/materials/count-status/{eventId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/getAllMaterialsCount)
#### d. Create material:
> [/api/materials/create](http://34.124.203.109/swagger-ui/index.html#/material-controller/createMaterial)
#### e. Search material by name:
> [/api/materials/search](http://34.124.203.109/swagger-ui/index.html#/material-controller/SearchMaterialByName)
####  a. Update handler by material id:
> [/api/materials/handler/{materialId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/updateHandlerByMaterialId)
#### b. Update material status by id:
> [/api/materials/status/{materialId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/updateMaterialStatus)
#### c. Update supporters by material id:
> [/api/materials/supporters/{materialId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/updateSupportersByMaterialId)
#### d. Delete material by id:
> [/api/materials/delete/{materialId}](http://34.124.203.109/swagger-ui/index.html#/material-controller/deleteMaterialById)
#### e. Deletes material by id:
> [/api/materials/deletes](http://34.124.203.109/swagger-ui/index.html#/material-controller/deletesMaterialByIds)
#### Example:
```
{
  "supporters": {
    "data": [
        {
            "name" : "Menglim",
            "profile" : "123.png"
        },
        {
            "name" : "Dara",
            "profile" : "123.png"
        }
    ]
  }
}

```
