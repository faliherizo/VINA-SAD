package ca.vinaitsolution.telesoin.domain.sante;

/**
 * Voie par laquelle la température a été prise.
 *
 * <p>Obligatoire dès qu'une température est relevée, et repris du socle Info-Santé qui la porte
 * depuis toujours : <strong>38,2 °C par voie axillaire et 38,2 °C par voie rectale ne décrivent pas
 * le même état</strong>. Comparer deux relevés sans connaître la voie produit une tendance fausse,
 * et c'est le genre d'erreur qu'aucune relecture ne rattrape parce que les chiffres sont plausibles.
 */
public enum VoieDeTemperature {
    BUCCALE("Buccale"),
    AXILLAIRE("Axillaire"),
    RECTALE("Rectale"),
    TYMPANIQUE("Tympanique"),
    TEMPORALE("Temporale");

    private final String libelle;

    VoieDeTemperature(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
