import { useEffect, useRef, useState } from "react";
import Editor from "@monaco-editor/react";
import submittedCode from "./solution.py?raw";

import exampleCode from "./examples.py?raw";

const files = { "solution.py": submittedCode, "examples.py": exampleCode };
const INITIAL_REFERENCE = { file: "solution.py", startLine: 5, endLine: 8 };
const ALGORITHM_PATH = "file:///algorithm/submission";
const languages = {
  python: { name: "Python", file: "solution.py" },
  java: { name: "Java", file: "Main.java" },
  cpp: { name: "C++", file: "solution.cpp" },
  javascript: { name: "JavaScript", file: "solution.js" },
};
const editorOptions = {
  minimap: { enabled: false },
  folding: false,
  scrollBeyondLastLine: false,
  automaticLayout: true,
  renderLineHighlight: "none",
  occurrencesHighlight: "off",
  lineNumbersMinChars: 3,
  fontSize: 15,
  lineHeight: 26,
  padding: { top: 16, bottom: 16 },
};

export default function App() {
  const viewer = useRef(null);
  const highlight = useRef(null);
  const [isAlgorithm, setIsAlgorithm] = useState(false);
  const [language, setLanguage] = useState("python");
  const fileNames = isAlgorithm ? [languages[language].file] : Object.keys(files);
  const [openFile, setOpenFile] = useState(INITIAL_REFERENCE.file);
  const [targetFile, setTargetFile] = useState(INITIAL_REFERENCE.file);
  const [editing, setEditing] = useState(false);
  const [startInput, setStartInput] = useState(String(INITIAL_REFERENCE.startLine));
  const [endInput, setEndInput] = useState(String(INITIAL_REFERENCE.endLine));
  const [activeReference, setActiveReference] = useState(null);
  const [error, setError] = useState("");

  // path 전환이 완료된 뒤에만 목표 줄로 스크롤한다.
  useEffect(() => {
    if (openFile === activeReference?.file) {
      viewer.current.editor.revealLinesInCenterIfOutsideViewport(
        activeReference.startLine, activeReference.endLine
      );
    }
  }, [openFile, activeReference]);

  function clearHighlight() {
    if (highlight.current) {
      const { model, ids } = highlight.current;
      model.deltaDecorations(ids, []);
      highlight.current = null;
    }
  }

  function changeMode() {
    clearHighlight();
    setActiveReference(null);
    setError("");
    setEditing(!editing);
  }

  function selectFormat(algorithm) {
    if (algorithm === isAlgorithm) return;
    clearHighlight();
    setActiveReference(null);
    setError("");
    setIsAlgorithm(algorithm);
    setEditing(true);
    const firstFile = algorithm ? languages[language].file : INITIAL_REFERENCE.file;
    setOpenFile(firstFile);
    setTargetFile(firstFile);
  }

  function changeLanguage(event) {
    const next = event.target.value;
    if (next === language) return;
    const confirmed = window.confirm(
      `${languages[next].name}로 변경하면 작성한 알고리즘형 코드가 지워집니다. 변경할까요?`
    );
    if (!confirmed) return;

    // 이 모델의 문서와 실행 취소 기록을 초기화한 후 React 상태를 갱신한다.
    viewer.current.models.get(ALGORITHM_PATH).setValue("");
    setLanguage(next);
    setOpenFile(languages[next].file);
    setTargetFile(languages[next].file);
    setError("");
  }

  // 입력창과 분리해 두면 나중에 서버가 준 객체도 같은 함수에 전달할 수 있다.
  function applyReference(reference) {
    const { models, monaco } = viewer.current;
    const { file, startLine, endLine } = reference;

    const model = models.get(isAlgorithm ? ALGORITHM_PATH : file);
    if (!fileNames.includes(file) || !model) {
      setError("제출 파일 목록에 없는 파일입니다.");
      return;
    }

    const lastLine = model.getLineCount();
    if (!Number.isInteger(startLine) || !Number.isInteger(endLine) ||
        startLine < 1 || endLine > lastLine || startLine > endLine) {
      setError(`1~${lastLine} 사이의 정수를 입력하세요. 시작 줄은 끝 줄보다 클 수 없습니다.`);
      return;
    }

    // Monaco의 줄·열 번호는 1부터 시작한다. 끝 줄도 강조 범위에 포함한다.
    const range = new monaco.Range(startLine, 1, endLine, model.getLineMaxColumn(endLine));
    clearHighlight();
    // 대상 모델에 직접 연결하므로 탭이 아직 바뀌지 않았어도 다른 파일에 칠해지지 않는다.
    const ids = model.deltaDecorations([], [{
      range,
      options: { isWholeLine: true, className: "reference-line" },
    }]);
    highlight.current = { model, ids };
    setOpenFile(file);
    setActiveReference(reference);
    setError("");
  }

  function handleMount(editor, monaco) {
    // 탭과 참조 데이터가 동일한 URI로 동일한 문서를 찾는다.
    const models = new Map();
    for (const [file, code] of Object.entries({ ...files, [ALGORITHM_PATH]: "" })) {
      const uri = monaco.Uri.parse(file);
      const model = monaco.editor.getModel(uri) ?? monaco.editor.createModel(code, "python", uri);
      models.set(file, model);
    }
    editor.onDidDispose(() => {
      for (const model of models.values()) {
        if (!model.isDisposed()) model.dispose();
      }
    });
    viewer.current = { editor, monaco, models };
    applyReference(INITIAL_REFERENCE);
  }

  function handleSubmit(event) {
    event.preventDefault();
    applyReference({ file: targetFile, startLine: Number(startInput), endLine: Number(endInput) });
  }

  return (
    <>
      <header className="topbar">
        <span className="brand">Coplain</span>
        <span className="project-name">Monaco 프로토타입</span>
      </header>
      <main>
        <nav className="format-picker file-tabs" aria-label="풀이 형식">
          <button disabled={!viewer.current} aria-pressed={!isAlgorithm} onClick={() => selectFormat(false)}>과제형</button>
          <button disabled={!viewer.current} aria-pressed={isAlgorithm} onClick={() => selectFormat(true)}>알고리즘형</button>
        </nav>
        <h1>{editing ? "풀이 편집기" : "제출 코드 뷰어"}</h1>
        <p className="intro">{!editing ? "질문이 참조하는 파일과 줄 범위를 선택하세요."
          : isAlgorithm ? "코드를 작성한 뒤 언어를 변경해 보세요."
          : "파일을 수정하고 다른 탭으로 이동해 작성한 내용을 확인하세요."}</p>
        <div className="workspace">
          <section className="panel" aria-label="코드 편집 영역">
            <header className="filebar">
              {isAlgorithm ? (
                <div className="language-picker">
                  <strong>{languages[language].file}</strong>
                  <label>언어
                    <select value={language} onChange={changeLanguage} disabled={!editing}>
                      {Object.entries(languages).map(([id, item]) => (
                        <option key={id} value={id}>{item.name}</option>
                      ))}
                    </select>
                  </label>
                </div>
              ) : <nav className="file-tabs" aria-label="파일 탭">
                {Object.keys(files).map(file => (
                  <button key={file} aria-pressed={file === openFile}
                    onClick={() => setOpenFile(file)}>{file}</button>
                ))}
              </nav>}
              <button className="mode" onClick={changeMode} disabled={!viewer.current}>
                {editing ? "면접 보기" : "풀이 편집"}
              </button>
            </header>
            <Editor
              height="clamp(400px, 64vh, 620px)"
              path={isAlgorithm ? ALGORITHM_PATH : openFile}
              language={isAlgorithm ? language : "python"}
              defaultValue={isAlgorithm ? "" : files[openFile]}
              options={{ ...editorOptions, readOnly: !editing, domReadOnly: !editing,
                ariaLabel: editing ? "풀이 코드 편집" : "제출 코드 (읽기 전용)" }}
              onMount={handleMount}
              loading="에디터를 여는 중…"
            />
          </section>
          <aside className="panel settings">
            <h2>참조 코드 위치</h2>
            <form onSubmit={handleSubmit} noValidate>
              <label>참조 파일
                <select value={targetFile} onChange={event => setTargetFile(event.target.value)}>
                  {fileNames.map(file => <option key={file}>{file}</option>)}
                </select>
              </label>
              <div className="fields">
                <label>시작 줄
                  <input type="number" min="1" step="1" value={startInput}
                    onChange={(event) => setStartInput(event.target.value)} />
                </label>
                <label>끝 줄
                  <input type="number" min="1" step="1" value={endInput}
                    onChange={(event) => setEndInput(event.target.value)} />
                </label>
              </div>
              <button disabled={editing || !viewer.current}>강조 적용</button>
              {error && <p className="error" role="alert">{error}</p>}
            </form>
            <section className="payload" aria-live="polite">
              <h3>적용된 참조 데이터</h3>
              <pre>{activeReference ? JSON.stringify(activeReference, null, 2) : "적용된 참조 없음"}</pre>
            </section>
          </aside>
        </div>
      </main>
    </>
  );
}
