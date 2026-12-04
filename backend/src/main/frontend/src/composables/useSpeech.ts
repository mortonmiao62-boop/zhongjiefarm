/**
 * 浏览器原生语音能力封装：语音输入（Web Speech Recognition）与建议朗读（Speech Synthesis）。
 * - 不依赖后端、不上传音频，识别在浏览器内完成。
 * - 不支持的浏览器返回 canRecognizeSpeech()/canSpeak() = false，调用方据此隐藏按钮。
 * - 组件卸载 / 页面离开时务必调用 stopListening() 与 cancelSpeak()，避免残留录音或朗读。
 */

type RecognitionResultHandler = (text: string, isFinal: boolean) => void;
type RecognitionErrorHandler = (message: string) => void;

interface SpeechRecognitionEventLike {
  resultIndex: number;
  results: {
    length: number;
    [index: number]: {
      isFinal: boolean;
      [altIndex: number]: { transcript: string };
    };
  };
}

interface SpeechRecognitionLike {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
  abort(): void;
}

type RecognitionCtor = new () => SpeechRecognitionLike;

function recognitionCtor(): RecognitionCtor | undefined {
  if (typeof window === "undefined") return undefined;
  const scope = window as unknown as {
    SpeechRecognition?: RecognitionCtor;
    webkitSpeechRecognition?: RecognitionCtor;
  };
  return scope.SpeechRecognition || scope.webkitSpeechRecognition;
}

export function canRecognizeSpeech(): boolean {
  return !!recognitionCtor();
}

export function canSpeak(): boolean {
  return (
    typeof window !== "undefined" &&
    typeof window.speechSynthesis !== "undefined" &&
    typeof window.SpeechSynthesisUtterance !== "undefined"
  );
}

/** 语音输入：创建一次性的识别会话。返回控制器，可随时停止。 */
export function createVoiceInput(
  onResult: RecognitionResultHandler,
  onError?: RecognitionErrorHandler,
): { stop: () => void } | null {
  const Ctor = recognitionCtor();
  if (!Ctor) return null;

  const recognition = new Ctor();
  recognition.lang = "zh-CN";
  recognition.continuous = true;
  recognition.interimResults = true;
  recognition.maxAlternatives = 1;

  recognition.onresult = (event) => {
    let finalText = "";
    let interimText = "";
    for (let i = event.resultIndex; i < event.results.length; i++) {
      const result = event.results[i];
      const transcript = result[0]?.transcript || "";
      if (result.isFinal) finalText += transcript;
      else interimText += transcript;
    }
    if (finalText) onResult(finalText, true);
    if (interimText) onResult(interimText, false);
  };

  recognition.onerror = (event) => {
    const messages: Record<string, string> = {
      "not-allowed": "未获得麦克风权限，请在浏览器设置中允许访问麦克风。",
      "service-not-allowed": "语音服务不可用，请检查浏览器设置。",
      "no-speech": "没有识别到声音，请靠近麦克风再试一次。",
      network: "语音识别需要网络连接，请检查后重试。",
      aborted: "",
    };
    const message = messages[event.error];
    if (message) onError?.(message);
  };

  recognition.onend = () => {
    // 会话自然结束时不做处理，由调用方根据 onResult(final) 决定后续动作。
  };

  try {
    recognition.start();
  } catch {
    onError?.("语音识别启动失败，请使用键盘输入。");
    return null;
  }

  return {
    stop: () => {
      try {
        recognition.stop();
      } catch {
        // 已停止时忽略
      }
    },
  };
}

/** 朗读文本。重复调用会先取消上一段，避免叠加。 */
export function speak(text: string, onEnd?: () => void): boolean {
  if (!canSpeak() || !text.trim()) return false;
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = "zh-CN";
  utterance.rate = 1;
  utterance.pitch = 1;
  if (onEnd) utterance.onend = onEnd;
  window.speechSynthesis.speak(utterance);
  return true;
}

export function cancelSpeak(): void {
  if (canSpeak()) window.speechSynthesis.cancel();
}
