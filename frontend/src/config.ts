export const DISTRIBUTOR_API =
  import.meta.env.VITE_DISTRIBUTOR_API ?? 'http://localhost:8080/distributor';
export const LOCUST_MASTER =
  import.meta.env.VITE_LOCUST_MASTER ?? 'http://localhost:8089';
export const ANALYSER_HOST =
  import.meta.env.VITE_ANALYSER_HOST ?? 'localhost';

export interface TestAnalyser {
  port: number;
  url: string;
  weight: number;
}

export const TEST_ANALYSERS: TestAnalyser[] = [
  { port: 8001, url: 'http://analyser8001:8001', weight: 1 },
  { port: 8002, url: 'http://analyser8002:8002', weight: 1 },
  { port: 8003, url: 'http://analyser8003:8003', weight: 1 },
  { port: 8004, url: 'http://analyser8004:8004', weight: 1 },
  { port: 8005, url: 'http://analyser8005:8005', weight: 1 },
  { port: 8006, url: 'http://analyser8006:8006', weight: 1 },
];
