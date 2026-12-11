const fs = require("node:fs");
const path = require("node:path");
const http = require("node:http");
const express = require("express");
const cors = require("cors");
const { WebSocketServer } = require("ws");

const PORT = Number(process.env.PORT || 3000);
const HOST = process.env.HOST || "0.0.0.0";
const DATA_DIR = path.join(__dirname, "data");
const DB_FILE = path.join(DATA_DIR, "db.json");

if (!fs.existsSync(DATA_DIR)) {
  fs.mkdirSync(DATA_DIR, { recursive: true });
}

function defaultState() {
  return {
    exams: [],
    questions: [],
    examQuestionRefs: [],
    students: [],
    sessions: [],
    answers: [],
    auditLogs: [],
    staffRoles: []
  };
}

function loadDb() {
  try {
    if (fs.existsSync(DB_FILE)) {
      return JSON.parse(fs.readFileSync(DB_FILE, "utf8"));
    }
  } catch (err) {
    console.error("Failed to read db.json, initializing fresh store:", err.message);
  }
  return defaultState();
}

let db = loadDb();

function saveDb() {
  fs.writeFileSync(DB_FILE, JSON.stringify(db, null, 2));
}

const app = express();
app.use(cors());
app.use(express.json({ limit: "10mb" }));

const server = http.createServer(app);
const wss = new WebSocketServer({ server, path: "/ws" });

function broadcastMonitorEvent(event) {
  const payload = JSON.stringify(event);
  for (const client of wss.clients) {
    if (client.readyState === 1) {
      client.send(payload);
    }
  }
}

wss.on("connection", (ws) => {
  ws.send(JSON.stringify({ type: "CONNECTED", message: "ExamPulse WS ready" }));
});

// Web Student Portal routes (accessible from any browser via shared exam link)
const EXAM_HTML_PATH = path.join(__dirname, "public", "exam.html");

app.get("/", (_req, res) => {
  res.sendFile(EXAM_HTML_PATH);
});

app.get("/join", (_req, res) => {
  res.sendFile(EXAM_HTML_PATH);
});

app.get("/join/:code", (_req, res) => {
  res.sendFile(EXAM_HTML_PATH);
});

// 1. Health check
app.get("/api/health", (_req, res) => {
  res.json({
    status: "ok",
    service: "exampulse-local-server",
    database: "json-file-store",
    timestamp: Date.now()
  });
});

// 2. Full snapshot sync (Host pull / push)
app.get("/api/sync/snapshot", (_req, res) => {
  res.json(db);
});

app.post("/api/sync/push", (req, res) => {
  const body = req.body || {};
  db = {
    exams: Array.isArray(body.exams) ? body.exams : db.exams,
    questions: Array.isArray(body.questions) ? body.questions : db.questions,
    examQuestionRefs: Array.isArray(body.examQuestionRefs) ? body.examQuestionRefs : db.examQuestionRefs,
    students: Array.isArray(body.students) ? body.students : db.students,
    sessions: Array.isArray(body.sessions) ? body.sessions : db.sessions,
    answers: Array.isArray(body.answers) ? body.answers : db.answers,
    auditLogs: Array.isArray(body.auditLogs) ? body.auditLogs : db.auditLogs,
    staffRoles: Array.isArray(body.staffRoles) ? body.staffRoles : db.staffRoles
  };
  saveDb();
  res.json({ status: "synced", syncedAt: Date.now() });
});

// 3. Student Join
app.post("/api/student/join", (req, res) => {
  const { codeOrLink = "", studentCode = "", passcode = "" } = req.body || {};
  const trimmed = String(codeOrLink).trim();
  const tokenMatch = trimmed.match(/token=([A-Za-z0-9\-]+)/);
  const token = tokenMatch ? tokenMatch[1] : (trimmed.toUpperCase().startsWith("TOK-") ? trimmed : null);

  let session = null;
  let exam = null;
  let student = null;

  if (token) {
    session = db.sessions.find((s) => s.individualLinkToken === token);
    if (!session) return res.status(404).json({ error: "Individual token not recognized" });
    exam = db.exams.find((e) => e.id === session.examId);
    student = db.students.find((st) => st.id === session.studentId);
    if (studentCode.trim() && String(student?.studentCode).toUpperCase() !== studentCode.trim().toUpperCase()) {
      return res.status(401).json({ error: "Student code does not match this personal exam link" });
    }
    if (passcode.trim() && student?.passcode !== passcode.trim()) {
      return res.status(401).json({ error: "Incorrect student passcode" });
    }
  } else {
    const code = trimmed.split("/join/").pop().split("?")[0].trim().toUpperCase();
    exam = db.exams.find((e) => String(e.accessCode).toUpperCase() === code);
    if (!exam) return res.status(404).json({ error: `Exam code '${code}' not found` });
    student = db.students.find((st) => String(st.studentCode).toUpperCase() === String(studentCode).trim().toUpperCase());
    if (!student) return res.status(401).json({ error: "Student not registered" });
    if (student.passcode !== String(passcode).trim()) return res.status(401).json({ error: "Incorrect passcode" });
    session = db.sessions.find((s) => s.examId === exam.id && s.studentId === student.id);
    if (!session) return res.status(403).json({ error: "Student is not allocated to this exam" });
  }

  const now = Date.now();
  if (exam.status === "DRAFT") {
    return res.status(403).json({ error: "This examination is still in Draft status." });
  }
  if (exam.status === "SCHEDULED" && now < exam.scheduledStartMillis) {
    return res.status(403).json({ error: "This examination has not opened yet." });
  }
  if (exam.status === "COMPLETED" && session.status !== "COMPLETED") {
    return res.status(403).json({ error: "This examination window has closed." });
  }

  session.loginTimeMillis = session.loginTimeMillis || now;
  session.lastActivityMillis = now;
  session.connectionStatus = "ONLINE";
  saveDb();

  const refIds = db.examQuestionRefs
    .filter((r) => r.examId === exam.id)
    .sort((a, b) => a.orderIndex - b.orderIndex)
    .map((r) => r.questionId);
  const questions = refIds
    .map((qid) => db.questions.find((q) => q.id === qid))
    .filter(Boolean)
    .map((q) => {
      if (session.status === "COMPLETED") return q;
      const { correctIndices, explanation, ...safeQuestion } = q;
      return { ...safeQuestion, correctIndices: [], explanation: "" };
    });
  const answers = db.answers.filter((a) => a.sessionId === session.id);

  broadcastMonitorEvent({
    type: "STUDENT_LOGIN",
    examId: exam.id,
    sessionId: session.id,
    studentId: student.id,
    status: session.status,
    answeredCount: session.answeredCount,
    totalQuestions: session.totalQuestions
  });

  res.json({ exam, student, session, questions, answers });
});

// 4. Start Exam Session
app.post("/api/student/sessions/:sessionId/start", (req, res) => {
  const sessionId = Number(req.params.sessionId);
  const session = db.sessions.find((s) => s.id === sessionId);
  if (!session) return res.status(404).json({ error: "Session not found" });

  const now = Date.now();
  if (session.status !== "COMPLETED") {
    session.status = "ACTIVE";
    session.startedAtMillis = session.startedAtMillis || now;
    session.lastActivityMillis = now;
    session.connectionStatus = "ONLINE";
    saveDb();
  }

  broadcastMonitorEvent({
    type: "EXAM_STARTED",
    examId: session.examId,
    sessionId: session.id,
    status: session.status,
    answeredCount: session.answeredCount,
    totalQuestions: session.totalQuestions
  });

  res.json(session);
});

// 5. Auto-save Answer
app.put("/api/student/sessions/:sessionId/answer", (req, res) => {
  const sessionId = Number(req.params.sessionId);
  const session = db.sessions.find((s) => s.id === sessionId);
  if (!session) return res.status(404).json({ error: "Session not found" });

  const { questionId, selectedIndices = [], markedForReview = false, currentQuestionIndex = 0 } = req.body || {};
  const now = Date.now();

  let answer = db.answers.find((a) => a.sessionId === sessionId && a.questionId === questionId);
  if (answer) {
    answer.selectedIndices = selectedIndices;
    answer.markedForReview = markedForReview;
    answer.savedAtMillis = now;
  } else {
    answer = {
      id: Date.now(),
      sessionId,
      questionId,
      selectedIndices,
      markedForReview,
      isCorrect: false,
      marksAwarded: 0,
      savedAtMillis: now
    };
    db.answers.push(answer);
  }

  const sessionAnswers = db.answers.filter((a) => a.sessionId === sessionId && a.selectedIndices.length > 0);
  session.answeredCount = sessionAnswers.length;
  session.currentQuestionIndex = currentQuestionIndex;
  session.lastActivityMillis = now;
  session.connectionStatus = "ONLINE";
  saveDb();

  broadcastMonitorEvent({
    type: "ANSWER_SAVED",
    examId: session.examId,
    sessionId: session.id,
    status: session.status,
    currentQuestionIndex: session.currentQuestionIndex,
    answeredCount: session.answeredCount,
    totalQuestions: session.totalQuestions
  });

  res.json(session);
});

// 6. Heartbeat
app.post("/api/student/sessions/:sessionId/heartbeat", (req, res) => {
  const sessionId = Number(req.params.sessionId);
  const session = db.sessions.find((s) => s.id === sessionId);
  if (!session) return res.status(404).json({ error: "Session not found" });

  const { currentQuestionIndex, elapsedSeconds } = req.body || {};
  if (typeof currentQuestionIndex === "number") session.currentQuestionIndex = currentQuestionIndex;
  if (typeof elapsedSeconds === "number") session.timeSpentSeconds = elapsedSeconds;
  session.lastActivityMillis = Date.now();
  session.connectionStatus = "ONLINE";
  saveDb();

  broadcastMonitorEvent({
    type: "HEARTBEAT",
    examId: session.examId,
    sessionId: session.id,
    currentQuestionIndex: session.currentQuestionIndex,
    timeSpentSeconds: session.timeSpentSeconds
  });

  res.json(session);
});

// 7. Focus / Tab-Switch Alert
app.post("/api/student/sessions/:sessionId/focus-alert", (req, res) => {
  const sessionId = Number(req.params.sessionId);
  const session = db.sessions.find((s) => s.id === sessionId);
  if (!session) return res.status(404).json({ error: "Session not found" });

  session.tabSwitchCount = (session.tabSwitchCount || 0) + 1;
  session.lastActivityMillis = Date.now();
  saveDb();

  broadcastMonitorEvent({
    type: "FOCUS_ALERT",
    examId: session.examId,
    sessionId: session.id,
    tabSwitchCount: session.tabSwitchCount
  });

  res.json(session);
});

// 8. Submit & Evaluate
app.post("/api/student/sessions/:sessionId/submit", (req, res) => {
  const sessionId = Number(req.params.sessionId);
  const session = db.sessions.find((s) => s.id === sessionId);
  if (!session) return res.status(404).json({ error: "Session not found" });
  if (session.status === "COMPLETED") return res.json(session);

  const exam = db.exams.find((e) => e.id === session.examId);
  const refIds = db.examQuestionRefs.filter((r) => r.examId === session.examId).map((r) => r.questionId);
  const questions = refIds.map((qid) => db.questions.find((q) => q.id === qid)).filter(Boolean);

  let totalScore = 0;
  let maxScore = 0;
  let answeredCount = 0;

  for (const q of questions) {
    maxScore += q.marks;
    const ans = db.answers.find((a) => a.sessionId === sessionId && a.questionId === q.id);
    const selected = (ans?.selectedIndices || []).slice().sort((a, b) => a - b);
    const correct = (q.correctIndices || []).slice().sort((a, b) => a - b);

    if (selected.length > 0) {
      answeredCount++;
      const isCorrect = selected.length === correct.length && selected.every((v, i) => v === correct[i]);
      const awarded = isCorrect ? q.marks : (exam?.negativeMarkingEnabled ? -q.negativeMarks : 0);
      totalScore += awarded;
      if (ans) {
        ans.isCorrect = isCorrect;
        ans.marksAwarded = awarded;
      }
    }
  }

  const rounded = Math.round(totalScore * 100) / 100;
  const pct = maxScore > 0 ? (rounded / maxScore) * 100 : 0;

  session.status = "COMPLETED";
  session.submittedAtMillis = Date.now();
  session.lastActivityMillis = session.submittedAtMillis;
  session.answeredCount = answeredCount;
  session.totalQuestions = questions.length;
  session.score = rounded;
  session.maxScore = maxScore;
  session.passed = pct >= (exam?.passingPercentage ?? 50);
  session.autoSubmitted = Boolean(req.body?.autoSubmitted);
  saveDb();

  broadcastMonitorEvent({
    type: "EXAM_SUBMITTED",
    examId: session.examId,
    sessionId: session.id,
    status: session.status,
    answeredCount: session.answeredCount,
    totalQuestions: session.totalQuestions,
    score: session.score,
    passed: session.passed
  });

  res.json(session);
});

server.listen(PORT, HOST, () => {
  console.log(`ExamPulse Local Server listening on http://${HOST}:${PORT}`);
  console.log(`WebSocket monitor endpoint ready at ws://${HOST}:${PORT}/ws`);
});
