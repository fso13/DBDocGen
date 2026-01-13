<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>DBML Diagram<#if schema??>: ${schema.name}</#if><#if table??>: ${table.name}</#if> - ${database.databaseName}</title>
  <link rel="stylesheet" href="<#if table??>../../../../css/dbml-diagram.css<#elseif schema??>../../css/dbml-diagram.css<#else>css/dbml-diagram.css</#if>">
  <style>
    * {
      margin: 0;
      padding: 0;
      box-sizing: border-box;
    }

    body {
      font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
      height: 100vh;
      overflow: hidden;
      background: #1a1a1a;
      color: #e0e0e0;
    }

    .breadcrumb {
      padding: 10px 20px;
      background: #2d3748;
      border-bottom: 1px solid #4a5568;
      font-size: 13px;
    }

    .breadcrumb a {
      color: #4299e1;
      text-decoration: none;
    }

    .breadcrumb a:hover {
      text-decoration: underline;
    }

    .container {
      display: flex;
      height: calc(100vh - 40px);
    }

    .editor-panel {
      width: 400px;
      background: #2d3748;
      border-right: 1px solid #4a5568;
      display: flex;
      flex-direction: column;
      resize: horizontal;
      overflow: hidden;
      min-width: 300px;
      max-width: 60%;
      transition: width 0.3s ease;
    }

    .editor-panel.collapsed {
      width: 40px;
      min-width: 40px;
      max-width: 40px;
      resize: none;
    }

    .editor-panel.collapsed .editor-wrapper,
    .editor-panel.collapsed .editor-header h2,
    .editor-panel.collapsed .editor-controls button:not(#editor-collapse-btn),
    .editor-panel.collapsed .status-bar {
      display: none;
    }

    .editor-panel.collapsed .editor-header {
      justify-content: center;
      padding: 15px 10px;
    }

    .editor-panel.collapsed .editor-controls {
      justify-content: center;
    }

    .editor-panel.collapsed #editor-collapse-btn {
      display: block;
    }

    .editor-header {
      padding: 15px;
      background: #1a202c;
      border-bottom: 1px solid #4a5568;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .editor-header h2 {
      font-size: 16px;
      font-weight: 600;
      color: #e0e0e0;
    }

    .editor-controls {
      display: flex;
      gap: 8px;
    }

    .btn {
      padding: 6px 12px;
      background: #4299e1;
      color: white;
      border: none;
      border-radius: 4px;
      cursor: pointer;
      font-size: 12px;
      transition: background 0.2s;
    }

    .btn:hover {
      background: #3182ce;
    }

    .btn-secondary {
      background: #4a5568;
    }

    .btn-secondary:hover {
      background: #718096;
    }

    .editor-wrapper {
      flex: 1;
      position: relative;
      overflow: hidden;
    }

    #dbml-editor {
      width: 100%;
      height: 100%;
      padding: 15px;
      background: #1a202c;
      color: #e0e0e0;
      border: none;
      font-family: 'Monaco', 'Menlo', 'Ubuntu Mono', 'Consolas', monospace;
      font-size: 13px;
      line-height: 1.6;
      resize: none;
      outline: none;
      tab-size: 2;
      white-space: pre;
      overflow-wrap: normal;
      overflow-x: auto;
    }

    #dbml-editor::placeholder {
      color: #718096;
    }

    .diagram-panel {
      flex: 1;
      display: flex;
      flex-direction: column;
      background: #1a1a1a;
      overflow: hidden;
    }

    .diagram-header {
      padding: 15px 20px;
      background: #2d3748;
      border-bottom: 1px solid #4a5568;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .diagram-header h2 {
      font-size: 16px;
      font-weight: 600;
      color: #e0e0e0;
    }

    .diagram-controls {
      display: flex;
      gap: 8px;
      align-items: center;
    }

    .diagram-controls select {
      padding: 6px 10px;
      background: #4a5568;
      color: white;
      border: 1px solid #718096;
      border-radius: 4px;
      font-size: 12px;
      cursor: pointer;
    }

    #diagram-container {
      flex: 1;
      width: 100%;
      border: none;
      background: #1a1a1a;
    }

    .error-message {
      position: absolute;
      bottom: 10px;
      left: 10px;
      right: 10px;
      padding: 10px;
      background: #e53e3e;
      color: white;
      border-radius: 4px;
      font-size: 12px;
      display: none;
      z-index: 1000;
    }

    .error-message.show {
      display: block;
    }

    .status-bar {
      padding: 8px 15px;
      background: #1a202c;
      border-top: 1px solid #4a5568;
      font-size: 11px;
      color: #a0aec0;
      display: flex;
      justify-content: space-between;
    }

    @media (max-width: 768px) {
      .container {
        flex-direction: column;
      }

      .editor-panel {
        width: 100%;
        height: 40vh;
        border-right: none;
        border-bottom: 1px solid #4a5568;
        resize: vertical;
      }
    }
  </style>
</head>
<body>
  <div class="breadcrumb">
    <#if schema??>
      <#if table??>
        <a href="../../../../index.html">Home</a> / 
        <a href="../../schema.html">Schema: ${schema.name}</a> / 
        <a href="../${table.name}.html">Table: ${table.name}</a> / 
        DBML Diagram
      <#elseif schema??>
        <a href="../../index.html">Home</a> / 
        <a href="schema.html">Schema: ${schema.name}</a> / 
        DBML Diagram
      </#if>
    <#else>
      <a href="index.html">Home</a> / DBML Diagram
    </#if>
  </div>

  <div class="container">
    <!-- Панель редактора -->
    <div class="editor-panel">
      <div class="editor-header">
        <h2>DBML Editor</h2>
        <div class="editor-controls">
          <button class="btn btn-secondary" onclick="formatCode()">Format</button>
          <button class="btn btn-secondary" onclick="clearEditor()">Clear</button>
          <button class="btn btn-secondary" id="editor-collapse-btn" onclick="toggleEditorCollapse()" title="Свернуть редактор">◄</button>
        </div>
      </div>
      <div class="editor-wrapper">
        <textarea id="dbml-editor" placeholder="Enter your DBML code here..."></textarea>
        <div class="error-message" id="error-message"></div>
      </div>
      <div class="status-bar">
        <span id="status-text">Ready</span>
        <span id="line-count">Lines: 0</span>
      </div>
    </div>

    <!-- Панель диаграммы -->
    <div class="diagram-panel">
      <div class="diagram-header">
        <h2>Diagram</h2>
        <div class="diagram-controls">
          <select id="theme-select" onchange="changeTheme()">
            <option value="light">Light</option>
            <option value="dark" selected>Dark</option>
          </select>
          <select id="line-style" onchange="changeLineStyle()">
            <option value="straight">Straight</option>
            <option value="curved">Curved</option>
            <option value="orthogonal" selected>Orthogonal</option>
          </select>
          <button class="btn" onclick="if (diagram) diagram.zoomIn()">Zoom In</button>
          <button class="btn" onclick="if (diagram) diagram.zoomOut()">Zoom Out</button>
          <button class="btn" onclick="if (diagram) diagram.resetView()">Reset</button>
          <button class="btn" onclick="if (diagram) diagram.exportAsSVG()">Export SVG</button>
          <button class="btn" onclick="if (diagram) diagram.exportAsPNG()">Export PNG</button>
        </div>
      </div>
      <div id="diagram-container"></div>
    </div>
  </div>

  <script src="<#if table??>../../../../js/dbml-diagram.min.js<#elseif schema??>../../js/dbml-diagram.min.js<#else>js/dbml-diagram.min.js</#if>"></script>
  
  <!-- Store DBML content in a script tag with proper escaping -->
  <script type="text/plain" id="dbml-content-raw"><#outputformat "plainText">${dbmlContent}</#outputformat></script>
  
  <script>
    <#noparse>
    // Store DBML content from template - read from script tag to avoid escaping issues
    const dbmlContentRawEl = document.getElementById('dbml-content-raw');
    const defaultDBML = dbmlContentRawEl ? dbmlContentRawEl.textContent : '';

    const editor = document.getElementById('dbml-editor');
    const errorMessage = document.getElementById('error-message');
    const statusText = document.getElementById('status-text');
    const lineCount = document.getElementById('line-count');
    let diagram = null;
    let updateTimeout = null;

    // Инициализация редактора
    if (editor && defaultDBML) {
      editor.value = defaultDBML;
      updateLineCount();
    } else {
      console.error('Editor not found or DBML content is empty');
      if (editor) {
        editor.value = '';
      }
    }

    // Инициализация диаграммы
    function initDiagram() {
      // Проверка наличия библиотеки
      const DBMLDiagramClass = window.DBMLDiagram?.DBMLDiagram || window.DBMLDiagram;
      if (!DBMLDiagramClass) {
        showError('DBML Diagram library not loaded. Please check console for details.');
        statusText.textContent = 'Error: Library not loaded';
        return;
      }

      if (diagram) {
        diagram.updateCode(editor.value);
      } else {
        try {
          diagram = new DBMLDiagramClass({
            container: '#diagram-container',
            dbmlCode: editor.value,
            theme: 'dark',
            layout: 'auto',
            tableWidth: 280,
            tableSpacing: 150,
            lineStyle: 'orthogonal',
            showGrid: false,
            showNavigation: true,
            colors: {
              tableHeader: '#4a5568',
              tableBody: '#2d3748',
              primaryKey: '#f56565',
              foreignKey: '#4299e1'
            }
          });
          window.diagram = diagram;
        } catch (error) {
          console.error('Error initializing diagram:', error);
          showError('Failed to initialize diagram: ' + error.message);
          statusText.textContent = 'Error';
        }
      }
    }

    // Обновление диаграммы при изменении кода
    editor.addEventListener('input', () => {
      updateLineCount();
      statusText.textContent = 'Typing...';
      hideError();

      // Debounce обновления диаграммы
      clearTimeout(updateTimeout);
      updateTimeout = setTimeout(() => {
        try {
          initDiagram();
          statusText.textContent = 'Ready';
        } catch (error) {
          showError(error.message);
          statusText.textContent = 'Error';
        }
      }, 500);
    });

    // Обновление счетчика строк
    function updateLineCount() {
      if (editor && lineCount) {
        const lines = editor.value.split('\n').length;
        lineCount.textContent = `Lines: ${lines}`;
      }
    }

    // Показ ошибки
    function showError(message) {
      errorMessage.textContent = `Error: ${message}`;
      errorMessage.classList.add('show');
      setTimeout(() => {
        errorMessage.classList.remove('show');
      }, 5000);
    }

    // Скрытие ошибки
    function hideError() {
      errorMessage.classList.remove('show');
    }

    // Форматирование кода (простое)
    window.formatCode = function() {
      const code = editor.value;
      // Простое форматирование - добавляем отступы
      const lines = code.split('\n');
      let indent = 0;
      const formatted = lines.map(line => {
        const trimmed = line.trim();
        if (!trimmed) return '';

        if (trimmed.includes('}')) {
          indent = Math.max(0, indent - 1);
        }

        const formattedLine = '  '.repeat(indent) + trimmed;

        if (trimmed.includes('{') && !trimmed.includes('}')) {
          indent++;
        }

        return formattedLine;
      }).join('\n');

      editor.value = formatted;
      updateLineCount();
      editor.dispatchEvent(new Event('input'));
    };

    // Очистка редактора
    window.clearEditor = function() {
      if (confirm('Clear editor? This action cannot be undone.')) {
        editor.value = '';
        updateLineCount();
        editor.dispatchEvent(new Event('input'));
      }
    };

    // Смена темы
    window.changeTheme = function() {
      const theme = document.getElementById('theme-select').value;
      if (diagram) {
        diagram.changeTheme(theme);
      }
    };

    // Смена стиля линий
    window.changeLineStyle = function() {
      const style = document.getElementById('line-style').value;
      if (diagram) {
        diagram.renderer.updateConfig({ lineStyle: style });
        if (diagram.parsedData) {
          diagram.renderer.render(diagram.parsedData);
          diagram.interaction.reinit();
        }
      }
    };

    // Инициализация при загрузке
    function initializeWhenReady() {
      if (typeof window.DBMLDiagram !== 'undefined') {
        initDiagram();
      } else {
        // Retry after a short delay
        setTimeout(initializeWhenReady, 100);
      }
    }

    // Wait for DOM and library to be ready
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', initializeWhenReady);
    } else {
      initializeWhenReady();
    }

    // Поддержка Tab в редакторе
    editor.addEventListener('keydown', (e) => {
      if (e.key === 'Tab') {
        e.preventDefault();
        const start = editor.selectionStart;
        const end = editor.selectionEnd;
        editor.value = editor.value.substring(0, start) + '  ' + editor.value.substring(end);
        editor.selectionStart = editor.selectionEnd = start + 2;
      }
    });

    // Сворачивание редактора
    let editorCollapsed = false;
    window.toggleEditorCollapse = function() {
      const editorPanel = document.querySelector('.editor-panel');
      const collapseBtn = document.getElementById('editor-collapse-btn');
      
      if (!editorPanel) return;
      
      editorCollapsed = !editorCollapsed;
      editorPanel.classList.toggle('collapsed', editorCollapsed);
      
      if (collapseBtn) {
        collapseBtn.innerHTML = editorCollapsed ? '►' : '◄';
        collapseBtn.title = editorCollapsed ? 'Развернуть редактор' : 'Свернуть редактор';
      }
    };
    </#noparse>
  </script>
</body>
</html>