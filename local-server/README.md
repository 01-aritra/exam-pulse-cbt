# ExamPulse Server (Any-Device Web Exam Links + Android Host Sync)

This server powers both the **ExamPulse Android Host/Student App** and the **zero-install Web Student Exam Portal** (`/join/:code`), allowing students to take exams from any phone, tablet, or laptop browser simply by clicking the shared exam link.

## Option 1: Run Locally with Node.js
```bash
cd local-server
npm install
npm start
```
The server binds to `0.0.0.0:3000` and persists data to `local-server/data/db.json`.

## Option 2: Run with Docker Compose
```bash
cd local-server
docker compose up -d
```

## Distributing Exam Links to Any Device
1. Configure your server URL inside the **ExamPulse Host App -> Server** (for example `http://192.168.1.50:3000` on Wi-Fi/LAN or `https://exam.yourdomain.com` when hosted live) and tap **Push -> Server**.
2. In **Exams -> Links** (or **Monitor -> Share Link**), tap **Share** or **Copy**.
3. ExamPulse generates the live URL (`<YOUR_SERVER_URL>/join/<CODE>` or `<YOUR_SERVER_URL>/join/<CODE>?token=<TOKEN>`).
4. Send that link to students via WhatsApp, email, or LMS. Any student opening the link in **Chrome, Safari, Edge, or any mobile/desktop browser** lands directly on the interactive timed Exam Portal with zero installation required, while the Host watches live progress and tab-switch alerts in real time.
