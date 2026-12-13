package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

/**
 * Port de sortie : pousser un signal de sonnerie à un appareil, par une voie (US-634, ADR-0251). Une implémentation par
 * voie; ajouter une voie, c'est ajouter une implémentation, sans toucher à l'aiguillage.
 */
public interface PasserelleDeSonnerie {

    VoieDeSonnerie voie();

    /** Pousse le signal; rend l'issue, sans lever d'exception pour un refus ni pour une panne de la voie. */
    IssueDeSonnerie pousser(JetonDeSonnerie jeton, SignalDeSonnerie signal);
}
