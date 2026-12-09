package dev.emilabs.brasea.operations.inventory.domain;

/**
 * Tipos de movimentação aprovados na ENG-016. Consumo por pedido pertence à ENG-020.
 * Transferência entre unidades e data retroativa estão fora do escopo.
 */
public enum MovementType {
  /** Entrada de mercadoria. */
  RECEIPT(Effect.INFLOW, true),
  /** Ajuste positivo, com motivo. */
  ADJUSTMENT_IN(Effect.INFLOW, true),
  /** Ajuste negativo, com motivo. */
  ADJUSTMENT_OUT(Effect.OUTFLOW, true),
  /** Perda (quebra, vencimento, descarte), com motivo. */
  LOSS(Effect.OUTFLOW, true),
  /** Contagem: informa o valor contado; a diferença é calculada sob bloqueio. */
  COUNT(Effect.SET, true),
  /** Estorno de outra movimentação; só pela rota de estorno. */
  REVERSAL(Effect.OPPOSITE, false);

  enum Effect { INFLOW, OUTFLOW, SET, OPPOSITE }

  private final Effect effect;
  private final boolean recordable;

  MovementType(Effect effect, boolean recordable) {
    this.effect = effect;
    this.recordable = recordable;
  }

  Effect effect() {
    return effect;
  }

  /** Pode ser informado em POST /movements (REVERSAL só pela rota de estorno). */
  public boolean recordable() {
    return recordable;
  }

  public boolean inflow() {
    return effect == Effect.INFLOW;
  }

  public boolean requiresReason() {
    return this == ADJUSTMENT_IN || this == ADJUSTMENT_OUT || this == LOSS || this == REVERSAL;
  }

  /** Contagem e perda: o que o MANAGER registra com inventory.count (decisão 4 da ENG-016). */
  public boolean countOrLoss() {
    return this == COUNT || this == LOSS;
  }

  public static MovementType parseRecordable(String value) {
    if (value != null) {
      for (MovementType type : values()) {
        if (type.recordable && type.name().equals(value)) {
          return type;
        }
      }
    }
    throw InventoryRuleViolation.validation(
        "Tipo de movimentação inválido. Use RECEIPT, ADJUSTMENT_IN, ADJUSTMENT_OUT, LOSS ou COUNT.");
  }
}
