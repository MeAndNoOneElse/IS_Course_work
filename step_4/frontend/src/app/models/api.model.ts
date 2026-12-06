export interface FieldError {
  field: string;
  message: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ApiProblem {
  status: number;
  code: string;
  detail: string;
  title?: string;
  type?: string;
  instance?: string;
  errors: FieldError[];
  network: boolean;
}
