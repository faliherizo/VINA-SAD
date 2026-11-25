package ca.vinaitsolution.telesoin.domain.billetterie;

/** Les deux délais d'une demande de soutien : la prise en charge (réponse) et la résolution (ADR-0105). */
public record EcheancesDuBillet(Echeance priseEnCharge, Echeance resolution) {
}
