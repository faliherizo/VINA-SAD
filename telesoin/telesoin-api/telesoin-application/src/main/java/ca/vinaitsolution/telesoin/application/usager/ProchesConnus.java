package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.text.Collator;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Les proches déjà connus de l'établissement, proposés dès trois lettres quand on inscrit une personne-ressource à la
 * fiche (US-603) : les comptes actifs qui portent le rôle de proche.
 *
 * <p>La source est l'annuaire des comptes, jamais les personnes-ressources des autres fiches : les proposer dirait à
 * qui inscrit une fiche de qui tel proche s'occupe ailleurs. Seuls l'identifiant et le nom affiché sortent.
 */
public class ProchesConnus {

    static final String MODIFIER_LES_FICHES = "usager.fiches.modifier";

    /** En deçà, la recherche nommerait la moitié de l'établissement : elle attend trois caractères. */
    public static final int LETTRES_MINIMUM = 3;

    private static final int PROPOSITIONS_MAXIMUM = 10;

    /** L'ordre d'un annuaire : « Émilie » se range avec les E, non après le Z comme le voudrait son code. */
    private static final Comparator<Object> ORDRE_ALPHABETIQUE = Collator.getInstance(Locale.CANADA_FRENCH);

    private final DepotComptes comptes;

    public ProchesConnus(DepotComptes comptes) {
        this.comptes = comptes;
    }

    /** Un proche proposé : son identifiant de connexion et le nom que la fiche retiendra. */
    public record ProchePropose(String identifiant, String nom) {
    }

    /** Les proches dont le nom ou l'identifiant contient le texte saisi, accents et casse ignorés. */
    public List<ProchePropose> chercher(ContexteAutorisation contexte, String saisie) {
        contexte.exigerPermission(MODIFIER_LES_FICHES, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        String cherche = sansAccent(saisie == null ? "" : saisie.strip());
        if (cherche.length() < LETTRES_MINIMUM) {
            return List.of();
        }
        return comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.estActif() && compte.roles().contains(Role.ROLE_TS_PROCHE))
                .filter(compte -> sansAccent(compte.nomAffichage()).contains(cherche)
                        || sansAccent(compte.identifiant()).contains(cherche))
                .sorted(Comparator.comparing(CompteUtilisateur::nomAffichage, ORDRE_ALPHABETIQUE))
                .limit(PROPOSITIONS_MAXIMUM)
                .map(compte -> new ProchePropose(compte.identifiant(), compte.nomAffichage()))
                .toList();
    }

    private static String sansAccent(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
