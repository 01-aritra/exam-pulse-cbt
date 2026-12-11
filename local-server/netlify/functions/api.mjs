import fs from "node:fs";
import path from "node:path";
import { getStore } from "@netlify/blobs";

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PUT, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Content-Type": "application/json"
};

const TMP_DB_FILE = path.join("/tmp", "exampulse-db.json");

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

function normalizeDb(raw) {
  const base = defaultState();
  if (!raw || typeof raw !== "object") return base;
  return {
    exams: Array.isArray(raw.exams) ? raw.exams : base.exams,
    questions: Array.isArray(raw.questions) ? raw.questions : base.questions,
    examQuestionRefs: Array.isArray(raw.examQuestionRefs) ? raw.examQuestionRefs : base.examQuestionRefs,
    students: Array.isArray(raw.students) ? raw.students : base.students,
    sessions: Array.isArray(raw.sessions) ? raw.sessions : base.sessions,
    answers: Array.isArray(raw.answers) ? raw.answers : base.answers,
    auditLogs: Array.isArray(raw.auditLogs) ? raw.auditLogs : base.auditLogs,
    staffRoles: Array.isArray(raw.staffRoles) ? raw.staffRoles : base.staffRoles
  };
}

async function loadDb() {
  try {
    const store = getStore("exampulse");
    const data = await store.get("db", { type: "json" });
    if (data) return normalizeDb(data);
  } catch (err) {
    console.warn("Netlify Blobs read fallback:", err.message);
  }
  try {
    if (fs.existsSync(TMP_DB_FILE)) {
      return normalizeDb(JSON.parse(fs.readFileSync(TMP_DB_FILE, "utf8")));
    }
  } catch (_) {}
  return defaultState();
}

async function saveDb(db) {
  const normalized = normalizeDb(db);
  try {
    const store = getStore("exampulse");
    await store.setJSON("db", normalized);
    return;
  } catch (err) {
    console.warn("Netlify Blobs write fallback:", err.message);
  }
  fs.writeFileSync(TMP_DB_FILE, JSON.stringify(normalized));
}

function jsonResponse(payload, status = 200) {
  return new Response(JSON.stringify(payload), { status, headers: CORS_HEADERS });
}

export default async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: CORS_HEADERS });
  }

  const url = new URL(req.url);
  const routePath =
    url.pathname
      .replace(/^\/\.netlify\/functions\/api/, "")
      .replace(/^\/api/, "") || "/";

  let body = {};
  if (req.method === "POST" || req.method === "PUT") {
    try {
      body = await req.json();
    } catch (_) {
      body = {};
    }
  }

  // 1. Health check
  if (req.method === "GET" && routePath === "/health") {
    return jsonResponse({
      status: "ok",
      service: "exampulse-netlify-server",
      database: "netlify-blobs",
      timestamp: Date.now()
    });
  }

  // 2. Snapshot pull
  if (req.method === "GET" && routePath === "/sync/snapshot") {
    const db = await loadDb();
    return jsonResponse(db);
  }

  // 3. Snapshot push (Host -> Cloud)
  if (req.method === "POST" && routePath === "/sync/push") {
    const current = await loadDb();
    const updated = {
      exams: Array.isArray(body.exams) ? body.exams : current.exams,
      questions: Array.isArray(body.questions) ? body.questions : current.questions,
      examQuestionRefs: Array.isArray(body.examQuestionRefs) ? body.examQuestionRefs : current.examQuestionRefs,
      students: Array.isArray(body.students) ? body.students : current.students,
      sessions: Array.isArray(body.sessions) ? body.sessions : current.sessions,
      answers: Array.isArray(body.answers) ? body.answers : current.answers,
      auditLogs: Array.isArray(body.auditLogs) ? body.auditLogs : current.auditLogs,
      staffRoles: Array.isArray(body.staffRoles) ? body.staffRoles : current.staffRoles
    };
    await saveDb(updated);
    return jsonResponse({ status: "synced", syncedAt: Date.now() });
  }

  // 4. Student Join
  if (req.method === "POST" && routePath === "/student/join") {
    const db = await loadDb();
    const { codeOrLink = "", studentCode = "", passcode = "" } = body;
    const trimmed = String(codeOrLink).trim();
    const tokenMatch = trimmed.match(/token=([A-Za-z0-9\-]+)/);
    const token = tokenMatch
      ? tokenMatch[1]
      : trimmed.toUpperCase().startsWith("TOK-")
        ? trimmed
        : null;

    let session = null;
    let exam = null;
    let student = null;

    if (token) {
      session = db.sessions.find((s) => s.individualLinkToken === token);
      if (!session) return jsonResponse({ error: "Individual token not recognized" }, 404);
      exam = db.exams.find((e) => e.id === session.examId);
      student = db.students.find((st) => st.id === session.studentId);
      if (
        String(studentCode).trim() &&
        String(student?.studentCode).toUpperCase() !== String(studentCode).trim().toUpperCase()
      ) {
        return jsonResponse({ error: "Admission No. does not match this personal exam link" }, 401);
      }
      if (String(passcode).trim() && student?.passcode !== String(passcode).trim()) {
        return jsonResponse({ error: "Incorrect student password" }, 401);
      }
    } else {
      const code = trimmed.split("/join/").pop().split("?")[0].trim().toUpperCase();
      exam = db.exams.find((e) => String(e.accessCode).toUpperCase() === code);
      if (!exam) return jsonResponse({ error: `Exam code '${code}' not found` }, 404);
      student = db.students.find(
        (st) => String(st.studentCode).toUpperCase() === String(studentCode).trim().toUpperCase()
      );
      if (!student) return jsonResponse({ error: "Admission No. not registered" }, 401);
      if (student.passcode !== String(passcode).trim()) {
        return jsonResponse({ error: "Incorrect password (default is 123456)" }, 401);
      }
      session = db.sessions.find((s) => s.examId === exam.id && s.studentId === student.id);
      if (!session) return jsonResponse({ error: "Student is not allocated to this exam" }, 403);
    }

    const now = Date.now();
    if (exam.status === "DRAFT") {
      return jsonResponse({ error: "This examination is still in Draft status." }, 403);
    }
    if (exam.status === "SCHEDULED" && now < exam.scheduledStartMillis) {
      return jsonResponse({ error: "This examination has not opened yet." }, 403);
    }
    if (exam.status === "COMPLETED" && session.status !== "COMPLETED") {
      return jsonResponse({ error: "This examination window has closed." }, 403);
    }

    session.loginTimeMillis = session.loginTimeMillis || now;
    session.lastActivityMillis = now;
    session.connectionStatus = "ONLINE";
    await saveDb(db);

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

    return jsonResponse({ exam, student, session, questions, answers });
  }

  // 5. Session action routes
  const sessionMatch = routePath.match(/^\/student\/sessions\/(-?\d+)\/(start|answer|heartbeat|focus-alert|submit)$/);
  if (sessionMatch) {
    const sessionId = Number(sessionMatch[1]);
    const action = sessionMatch[2];
    const db = await loadDb();
    const session = db.sessions.find((s) => s.id === sessionId);
    if (!session) return jsonResponse({ error: "Session not found" }, 404);

    const now = Date.now();

    if (action === "start" && req.method === "POST") {
      if (session.status !== "COMPLETED") {
        session.status = "ACTIVE";
        session.startedAtMillis = session.startedAtMillis || now;
        session.lastActivityMillis = now;
        session.connectionStatus = "ONLINE";
        await saveDb(db);
      }
      return jsonResponse(session);
    }

    if (action === "answer" && req.method === "PUT") {
      const { questionId, selectedIndices = [], markedForReview = false, currentQuestionIndex = 0 } = body;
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
      await saveDb(db);
      return jsonResponse(session);
    }

    if (action === "heartbeat" && req.method === "POST") {
      const { currentQuestionIndex, elapsedSeconds } = body;
      if (typeof currentQuestionIndex === "number") session.currentQuestionIndex = currentQuestionIndex;
      if (typeof elapsedSeconds === "number") session.timeSpentSeconds = elapsedSeconds;
      session.lastActivityMillis = now;
      session.connectionStatus = "ONLINE";
      await saveDb(db);
      return jsonResponse(session);
    }

    if (action === "focus-alert" && req.method === "POST") {
      session.tabSwitchCount = (session.tabSwitchCount || 0) + 1;
      session.lastActivityMillis = now;
      await saveDb(db);
      return jsonResponse(session);
    }

    if (action === "submit" && req.method === "POST") {
      if (session.status === "COMPLETED") return jsonResponse(session);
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
          const awarded = isCorrect ? q.marks : exam?.negativeMarkingEnabled ? -q.negativeMarks : 0;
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
      session.submittedAtMillis = now;
      session.lastActivityMillis = now;
      session.answeredCount = answeredCount;
      session.totalQuestions = questions.length;
      session.score = rounded;
      session.maxScore = maxScore;
      session.passed = pct >= (exam?.passingPercentage ?? 50);
      session.autoSubmitted = Boolean(body?.autoSubmitted);
      await saveDb(db);
      return jsonResponse(session);
    }
  }

  return jsonResponse({ error: `Not found: ${req.method} ${routePath}` }, 404);
};
