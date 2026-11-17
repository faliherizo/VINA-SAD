package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/**
 * Ce qui s'ajoute à un événement après son ouverture, signé et daté : mesures et leur compte rendu,
 * preuves, compléments du signalement, observations de l'organisme.
 *
 * <p>Fermée : chaque nature a ses règles, et le registre n'accepte rien qu'il ne saurait relire.
 */
public sealed interface InscriptionAuRegistre
        permits MesureDeSecurite, CompteRenduDeMesure, Preuve, Complement, Observation {

    UUID identifiant();

    Signature signature();
}
