# Remote Executer

A Java Spring Boot service for queuing, managing, and executing shell scripts on a remote machine via SSH. It includes a builtin job scheduler that manages concurrent execution based on available CPU resources.

## Prerequisites
- Java 21
- Maven

## Configuration
Before starting, configure your SSH connection and maximum CPU capacity in `src/main/resources/application.properties`:
```properties
executor.capacity.cpus=8
executor.ssh.host=your.ssh.host
executor.ssh.username=your_username
executor.ssh.private-key=C:/path/to/your/private_key
```

## Starting the Application
Run the application locally using Maven:
```powershell
mvn spring-boot:run
```
The server will start on `http://localhost:8080`.

## Usage (PowerShell Examples)

The application exposes a REST API at `/api/jobs`. Use PowerShell's `Invoke-RestMethod` to interact with it.

### 1. Submit a Simple Job
Submit a script and specify how many CPUs it requires. The API returns a Job ID (UUID).
```powershell
$jobId = Invoke-RestMethod -Uri "http://localhost:8080/api/jobs" `
  -Method POST `
  -ContentType "application/json" `
  -Body '{"script": "echo ''Hello World''", "cpuCount": 2}'
  
Write-Output "Job ID: $jobId"
```

### 2. Submit a Job from a Local File
If you have a local script file (e.g., `myscript.sh`), you can read its contents and send it as a job. This approach safely escapes newlines and quotes.

**1. Create a variable with the file content:**
```powershell
$scriptContent = Get-Content -Raw -Path .\myscript.sh
```

**2. Create the JSON payload dynamically:**
```powershell
$body = @{
    script = $scriptContent
    cpuCount = 4
} | ConvertTo-Json
```

**3. Submit the job:**
```powershell
$jobId = Invoke-RestMethod -Uri "http://localhost:8080/api/jobs" -Method POST -ContentType "application/json" -Body $body

Write-Output "Job ID: $jobId"
```

### 3. Check Job Status
Check the current status (`QUEUED`, `IN_PROGRESS`, `FINISHED`, or `FAILED`).
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/$jobId"
```

### 4. Get Job Details (including Output/Logs)
Retrieve full details, including timestamps, allocated CPUs, and execution output/errors.
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/$jobId/details"
```

### 5. Check System State
See the current state of the Job Manager (e.g., `WAITING_FOR_RESOURCES` if the queue is waiting for CPUs to free up).
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/state"
```

## Resource Queueing
The system respects the `executor.capacity.cpus` limit. If you submit a job that requests more CPUs than are currently available, the job will be placed in a `QUEUED` state until running jobs finish and release their CPU allocations.
