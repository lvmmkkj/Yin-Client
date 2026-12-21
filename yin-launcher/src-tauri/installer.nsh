; Cores do visual novo nas telas de boas-vindas, conclusão e no cabeçalho do instalador.
!define MUI_BGCOLOR "0A0C12"
!define MUI_TEXTCOLOR "E2E8F0"
; O Windows desenha o texto das caixinhas em preto mesmo no fundo escuro; sem o tema, a cor vale.
!define MUI_FORCECLASSICCONTROLS

; Até a 0.1.x o launcher levava um Node junto; a pasta dele sai na atualização.
!macro NSIS_HOOK_PREINSTALL
  RMDir /r "$INSTDIR\core"
!macroend
