# Regra: as novidades da r0.2.7 ("0.2.7 2027") só aparecem depois da contagem

Vale para qualquer pessoa **e para qualquer IA** que mexa neste repositório.

- A versão do app é `r0.2.7-2027` (mostrada como "r0.2.7 2027").
- As novidades visíveis da r0.2.7 só aparecem para todos quando a contagem do Ano Novo acabar: **01/01/2027 00:00**, pelo relógio do celular.
- O administrador (conta `pedznbpk`) vê tudo antes.
- Como fazer: toda funcionalidade nova e visível da r0.2.7 fica atrás de `PlagRelease.open()` (ou `PlagRelease.openNow()` dentro de um composable). Está em `tokito/PlagRelease.kt`.
- Já protegidas pela data (`openNow()`): o nome/logo da edição no canto esquerdo e o Layout **Ano Novo** (aparece na lista de Layouts; liberado a todos quando a contagem acabar, o administrador vê antes).
- **Só do administrador, mesmo depois da data** (decisão do dono, 30/12): a tela Minecraft Rust Edition (`PlagRelease.adminNow()`), sua aba lateral, o botão "Rust Edition" da barra de cima e os botões Java/Rust da barra de baixo.
- Correções de bugs e de desempenho **não** ficam atrás da regra.
- Não é segurança: o nome de uma conta offline pode ser digitado por qualquer um.
