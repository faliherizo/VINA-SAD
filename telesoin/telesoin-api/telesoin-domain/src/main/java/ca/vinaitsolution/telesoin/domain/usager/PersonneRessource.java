package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Une personne-ressource de l'usager (critère 3.2 du Devis) : un proche, un voisin, un représentant
 * légal, que l'équipe doit pouvoir joindre — <strong>sans compte</strong> sur la plateforme.
 *
 * <p>Distincte du proche aidant titulaire d'un compte (consentement, messagerie) : la plupart des
 * personnes à joindre n'en auront jamais, et leur en exiger un pour figurer à la fiche ferait
 * disparaître de la fiche le voisin qui a la clé.
 *
 * <p>Au moins un moyen de la joindre : une personne-ressource qu'on ne peut pas joindre n'en est pas
 * une.
 *
 * @param lien lien avec l'usager (référentiel {@code lien-avec-l-usager})
 * @param role rôle auprès de l'usager (référentiel {@code role-de-personne-ressource})
 */
public record PersonneRessource(String nom, IdentifiantValeur lien, IdentifiantValeur role,
                                Optional<String> telephone, Optional<String> courriel) {

    public PersonneRessource {
        nom = SaisieDeFiche.exige(nom, 120, "Le nom de la personne-ressource");
        if (lien == null || role == null) {
            throw new RegleMetierViolee("refus.domaine.usager.personne-ressource-precise-son-lien-avec-usager",
                    "Une personne-ressource précise son lien avec l'usager et son rôle.");
        }
        telephone = SaisieDeFiche.facultatif(telephone, 40, "Le téléphone de la personne-ressource");
        courriel = SaisieDeFiche.courriel(courriel, "Le courriel de la personne-ressource");
        if (telephone.isEmpty() && courriel.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.usager.indiquez-moins-moyen-joindre-telephone-courriel",
                    "Indiquez au moins un moyen de joindre « {{nom}} » : téléphone ou courriel.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }

    /** La personne en une ligne, telle que l'historique la conserve. */
    public String enClair(Function<IdentifiantValeur, String> libelle) {
        String coordonnees = Stream.concat(telephone.stream(), courriel.stream()).collect(Collectors.joining(", "));
        return "%s (%s, %s) : %s".formatted(nom, libelle.apply(lien), libelle.apply(role), coordonnees);
    }
}
