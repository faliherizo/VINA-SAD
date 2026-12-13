package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Optional;

/**
 * Où une part de l'invitation peut partir à distance (US-644, ADR-0244) : le courriel et le téléphone <strong>déjà
 * inscrits à la fiche</strong>. Aucune adresse n'est saisie au moment de l'envoi : une adresse tapée à la volée est
 * celle qu'un tiers qui connaît le nom et la date de naissance dicterait pour prendre le compte. Un proche invité n'a
 * aucune coordonnée à la fiche de l'usager : son invitation se remet en main propre.
 *
 * @param nature    à qui l'invitation s'adresse
 * @param courriel  le courriel de la fiche, absent s'il n'y en a pas
 * @param telephone le téléphone de la fiche, absent s'il n'y en a pas
 */
public record CoordonneesDeRemise(NatureDInvitation nature, Optional<String> courriel, Optional<String> telephone) {

    public CoordonneesDeRemise {
        courriel = renseignee(courriel);
        telephone = renseignee(telephone);
    }

    /** Les coordonnées de la fiche de l'usager. */
    public static CoordonneesDeRemise deLaFiche(Usager usager) {
        return new CoordonneesDeRemise(NatureDInvitation.USAGER, usager.courriel(), usager.telephone());
    }

    /** Un proche invité : la fiche de l'usager ne porte pas ses coordonnées. */
    public static CoordonneesDeRemise duProche() {
        return new CoordonneesDeRemise(NatureDInvitation.PROCHE, Optional.empty(), Optional.empty());
    }

    /** Refuse la remise si une part qui voyage à distance n'a pas sa coordonnée à la fiche. */
    public void exigerPour(RemiseDeLInvitation remise) {
        if (remise.lienEnvoye()) {
            destinataire(remise.lien());
        }
        if (remise.codeEnvoye()) {
            destinataire(remise.code());
        }
    }

    /** L'adresse ou le numéro de la fiche pour ce canal à distance. */
    public String destinataire(CanalDeRemise canal) {
        if (nature == NatureDInvitation.PROCHE) {
            throw CoordonneeDeRemiseAbsente.procheEnMainPropre();
        }
        Optional<String> coordonnee = canal == CanalDeRemise.COURRIEL ? courriel : telephone;
        return coordonnee.orElseThrow(() -> canal == CanalDeRemise.COURRIEL
                ? CoordonneeDeRemiseAbsente.courriel() : CoordonneeDeRemiseAbsente.telephone());
    }

    private static Optional<String> renseignee(Optional<String> valeur) {
        return valeur == null ? Optional.empty() : valeur.map(String::strip).filter(texte -> !texte.isEmpty());
    }
}
