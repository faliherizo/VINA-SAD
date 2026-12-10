package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.text.Collator;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Les porteurs admissibles d'une tâche, lus sur les comptes de l'établissement et leurs rôles connus (ADR-0203) :
 * un compte actif qui détient la permission de gérer les tâches. La même règle répond à la recherche par les
 * premières lettres, pour que l'écran ne propose que qui la vérification acceptera.
 *
 * <p>Les permissions se résolvent comme ailleurs (rôles de départ du compte local et rôles personnalisés attribués,
 * ADR-0040), à partir des seuls ports de l'identité : la prise en charge ne dépend pas de la planification.
 */
public class PorteursConnusDesTaches implements PorteursDeTaches {

    static final String GERER = "prise-en-charge.taches.gerer";

    /** En deçà, la recherche nommerait la moitié de l'établissement : elle attend trois caractères. */
    public static final int LETTRES_MINIMUM = 3;

    private static final int PROPOSITIONS_MAXIMUM = 10;

    /** L'ordre d'un annuaire : « Émilie » se range avec les E, non après le Z comme le voudrait son code. */
    private static final Comparator<Object> ORDRE_ALPHABETIQUE = Collator.getInstance(Locale.CANADA_FRENCH);

    private final DepotComptes comptes;
    private final ChargementDesRoles roles;
    private final DepotAttributionsDeRoles attributions;

    public PorteursConnusDesTaches(DepotComptes comptes, ChargementDesRoles roles,
                                   DepotAttributionsDeRoles attributions) {
        this.comptes = comptes;
        this.roles = roles;
        this.attributions = attributions;
    }

    /** Un porteur proposé : son identifiant, que la tâche retient, et son nom, que l'écran affiche. */
    public record PorteurPropose(String identifiant, String nom) {
    }

    @Override
    public boolean peutRecevoir(ContexteAutorisation contexte, String porteur) {
        return porteur != null && comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.identifiant().equalsIgnoreCase(porteur.strip()))
                .anyMatch(compte -> admissible(contexte, compte));
    }

    /** Les porteurs dont le nom ou l'identifiant contient le texte saisi, accents et casse ignorés. */
    public List<PorteurPropose> chercher(ContexteAutorisation contexte, String saisie) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        String cherche = sansAccent(saisie == null ? "" : saisie.strip());
        if (cherche.length() < LETTRES_MINIMUM) {
            return List.of();
        }
        return comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> sansAccent(compte.nomAffichage()).contains(cherche)
                        || sansAccent(compte.identifiant()).contains(cherche))
                .filter(compte -> admissible(contexte, compte))
                .sorted(Comparator.comparing(CompteUtilisateur::nomAffichage, ORDRE_ALPHABETIQUE))
                .limit(PROPOSITIONS_MAXIMUM)
                .map(compte -> new PorteurPropose(compte.identifiant(), compte.nomAffichage()))
                .toList();
    }

    private boolean admissible(ContexteAutorisation contexte, CompteUtilisateur compte) {
        return compte.estActif() && roles.charger(contexte.etablissement())
                .permissionsDe(compte.roles(), attributions.rolesDe(contexte.etablissement(), compte.identifiant()))
                .contains(GERER);
    }

    private static String sansAccent(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
