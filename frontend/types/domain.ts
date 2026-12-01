/** Shapes returned by the backend API (see docs/api-documentation.md). */

export interface User {
  id: string;
  email: string;
  displayName: string;
  role: "STUDENT" | "ADMIN";
  /** UNAVAILABLE when the server sends no e-mail, so addresses cannot be confirmed. */
  emailVerification: "VERIFIED" | "PENDING" | "UNAVAILABLE";
  createdAt: string;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export const OPERATIONS = [
  "SOLVE",
  "SIMPLIFY",
  "EXPAND",
  "FACTOR",
  "DIFFERENTIATE",
  "INTEGRATE",
  "EVALUATE",
] as const;
export type Operation = (typeof OPERATIONS)[number];

export const OPERATION_LABELS: Record<Operation, string> = {
  SOLVE: "Solve",
  SIMPLIFY: "Simplify",
  EXPAND: "Expand",
  FACTOR: "Factor",
  DIFFERENTIATE: "Differentiate",
  INTEGRATE: "Integrate",
  EVALUATE: "Evaluate",
};

export interface Problem {
  id: string;
  title: string | null;
  inputLatex: string;
  source: "TYPED" | "IMAGE";
  topic: string | null;
  imageId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface SolutionStep {
  number: number;
  description: string;
  expressionLatex: string;
  explanation: string | null;
  verified: boolean;
}

export interface Solution {
  id: string;
  problemId: string;
  operation: Operation;
  status: "PENDING" | "COMPLETED" | "FAILED";
  inputLatex: string;
  variable: string | null;
  resultLatex: string;
  verified: boolean;
  verification: string;
  steps: SolutionStep[];
  concepts: string[];
  createdAt: string;
}

export interface Plot {
  inputLatex: string;
  variable: string;
  xMin: number;
  xMax: number;
  points: [number, number | null][];
}

export type PracticeTopic =
  | "LINEAR_EQUATIONS"
  | "QUADRATIC_EQUATIONS"
  | "EXPANDING"
  | "FACTORING"
  | "DERIVATIVES"
  | "INTEGRALS";
export type Difficulty = "EASY" | "MEDIUM" | "HARD";

export interface PracticeOptions {
  topics: { topic: PracticeTopic; label: string }[];
  difficulties: Difficulty[];
  maxQuestions: number;
}

export interface PracticeQuestion {
  id: string;
  position: number;
  instruction: string;
  questionLatex: string;
  attempts: number;
  solved: boolean;
  answerLatex: string | null;
}

export interface PracticeSet {
  id: string;
  topic: PracticeTopic;
  topicLabel: string;
  difficulty: Difficulty;
  questionCount: number;
  solvedCount: number;
  createdAt: string;
  questions?: PracticeQuestion[];
}

export interface AttemptResult {
  correct: boolean;
  attemptNumber: number;
  attemptsLeft: number;
  answerLatex: string | null;
}

export interface TopicProgress {
  topic: PracticeTopic;
  label: string;
  questions: number;
  attempted: number;
  solved: number;
  solvedFirstTry: number;
}

export interface PracticeProgress {
  topics: TopicProgress[];
  questions: number;
  attempted: number;
  solved: number;
  solvedFirstTry: number;
}

export interface ChatMessage {
  id: string;
  role: "USER" | "ASSISTANT";
  content: string;
  createdAt: string;
}

export interface ChatSession {
  id: string;
  problemId: string | null;
  title: string | null;
  createdAt: string;
  messages?: ChatMessage[];
}

export interface ChatExchange {
  userMessage: ChatMessage;
  tutorMessage: ChatMessage;
}

export interface ImageUpload {
  id: string;
  contentType: string;
  sizeBytes: number;
  recognition: { containsMath: boolean; latex: string | null; note: string | null };
  engineCheck: {
    status: "READABLE" | "UNREADABLE" | "UNAVAILABLE";
    inputLatex: string | null;
    kind: string | null;
    variables: string[];
    operations: Operation[];
    errorCode: string | null;
    errorMessage: string | null;
  } | null;
  createdAt: string;
}
