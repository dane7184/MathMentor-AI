/** Envelope returned by every backend endpoint (mirrors com.mathmentor.common.ApiResponse). */
export interface ApiResponse<T> {
  success: boolean;
  data?: T;
  error?: ApiError;
  timestamp: string;
}

export interface ApiError {
  code: string;
  message: string;
  /** Per-field messages, present only when code is VALIDATION_ERROR. */
  fields?: Record<string, string>;
}
