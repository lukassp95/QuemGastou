# Quem Gastou?

App Android para dividir a fatura de um cartão usado por várias pessoas.
**Só uma pessoa usa o app**: ela lança cada gasto dizendo quem gastou. Tudo fica salvo no celular, sem internet e sem cadastro.

## Uso

**Vários cartões:** toque no nome do cartão no topo para trocar ou criar outro (*+ Novo cartão*). Cada cartão tem suas pessoas, gastos e faturas.

**Aba Cartão:** nome, *melhor dia de compra* e *dia do vencimento*. Compras a partir do melhor dia vão para a fatura do mês seguinte. Ao importar um PDF que traga essas datas, o app preenche sozinho. No lançamento do gasto dá para trocar o mês da fatura na mão.

1. **Início:** painel do mês (troque o mês nas setas ‹ ›). Embaixo, "Parcelas que ainda vão vir" mostra a previsão dos próximos meses com quanto cada pessoa deve, barra colorida e aviso de gastos sem dono.
1. **Pessoas:** cadastre quem usa o cartão (ex.: Ana, Bruno, Caio, Duda).
2. **Gastos:** toque em *Lançar gasto* e escolha quem gastou. Depois informe valor, data, onde (opcional) e parcelas.
3. **Faturas:** quando a fatura fechar, toque em *Importar fatura (PDF)* e informe o vencimento. Se o PDF tiver senha, digite também; muitos bancos usam dígitos do CPF.
4. O app cruza **data + valor** e mostra quanto cada pessoa deve.

## Como o app decide quem gastou

| Situação | O que acontece |
|---|---|
| Só um gasto lançado bate com aquele valor e data | Identificado automaticamente |
| O banco lançou 1 a 3 dias depois | Ainda identifica |
| Duas pessoas com o mesmo valor no mesmo dia | Vai para "Escolher o dono" |
| Ninguém lançou (anuidade, IOF…) | Vai para "Escolher o dono" |
| Compra parcelada | Bate pelo valor da parcela, em todas as faturas |
| Parcelado com parcelas já pagas (ex.: 4 de 10) | Só aceita da 5/10 em diante |
| Você escolhe o dono de uma parcela que ninguém lançou (ex.: 1/10 → Ricardo) | As próximas parcelas já ficam com ele até a última |
| Lançado no app mas não está na fatura | Aparece no fim (pode cair na próxima) |

Toque em qualquer linha da fatura para trocar quem gastou.

## Rodar

Abra a pasta no **Android Studio**, espere o *Gradle Sync* e toque em ▶ Run.
Para gerar o instalador: *Build → Build APK(s)*.

## Estrutura

```
app/src/main/java/br/com/quemgastou/
  logica/   Conciliador (cruzamento), LeitorFatura (texto do PDF → linhas), Dinheiro
  dados/    Armazenamento (arquivo JSON no celular), PdfTexto
  ui/       telas Gastos, Faturas, Pessoas
app/src/test/  testes da lógica
```

## Limites

- Cada banco monta o PDF de um jeito. O leitor entende os formatos mais comuns
  (`15/12 LOJA 123,45`, `15 DEZ LOJA R$ 123,45`, `PARC 02/03`).
- Estornos e pagamentos são ignorados.
- Os dados ficam só neste celular, mas o backup automático do Google inclui o arquivo do app.
