package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.text.Collator;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Le personnel de l'établissement proposé dès trois caractères, là où un écran d'administration nomme un compte
 * (US-635, ADR-0239) : le port d'attache d'un intervenant, ses champs d'exercice.
 *
 * <p>Ces écrans demandaient l'identifiant de connexion exact. La recherche le remplace, sans élargir ce que la
 * personne voit déjà : elle n'est ouverte qu'à qui administre l'un de ces écrans, elle ne lit que les comptes
 * actifs de son établissement, et elle ne rend ni l'usager, ni son proche, ni un partenaire, ni le personnel d'un
 * milieu de vie — ils ont un compte, mais ne sont pas du personnel qu'on rattache.
 *
 * <p>Comme la recherche des porteurs de tâches (ADR-0203), elle ne rend qu'un nom et un identifiant : aucune donnée
 * de santé, donc aucune lecture de dossier à journaliser.
 */
public class IntervenantsConnus {

    static final String GERER_LES_RATTACHEMENTS = "organisation.rattachements.gerer";
    static final String ADMINISTRER_L_EXERCICE = "identite.exercice.administrer";

    /** En deçà, la recherche nommerait la moitié de l'établissement : elle attend trois caractères. */
    public static final int CARACTERES_MINIMUM = 3;

    /** Un sélecteur propose, il ne liste pas. */
    public static final int PROPOSITIONS_MAXIMUM = 10;

    private static final Set<Role> HORS_DU_PERSONNEL = EnumSet.of(Role.ROLE_TS_USAGER, Role.ROLE_TS_PROCHE,
            Role.ROLE_TS_PARTENAIRE, Role.ROLE_TS_MILIEU_VIE, Role.ROLE_TS_SUPER_ADMIN);

    /** L'ordre d'un annuaire : « Émilie » se range avec les E. */
    private static final Comparator<Object> ORDRE_ALPHABETIQUE = Collator.getInstance(Locale.CANADA_FRENCH);

    private final DepotComptes comptes;

    public IntervenantsConnus(DepotComptes comptes) {
        this.comptes = comptes;
    }

    /** Un intervenant proposé : l'identifiant que l'écran retient, le nom qu'il affiche. */
    public record IntervenantPropose(String identifiant, String nom) {
    }

    /** Les intervenants actifs dont le nom ou l'identifiant contient la saisie, accents et casse ignorés. */
    public List<IntervenantPropose> chercher(ContexteAutorisation contexte, String saisie) {
        exigerUnEcranQuiNommeLePersonnel(contexte);
        String cherche = sansAccent(saisie == null ? "" : saisie.strip());
        if (cherche.length() < CARACTERES_MINIMUM) {
            return List.of();
        }
        return comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(CompteUtilisateur::estActif)
                .filter(IntervenantsConnus::duPersonnel)
                .filter(compte -> sansAccent(compte.nomAffichage()).contains(cherche)
                        || sansAccent(compte.identifiant()).contains(cherche))
                .sorted(Comparator.comparing(CompteUtilisateur::nomAffichage, ORDRE_ALPHABETIQUE))
                .limit(PROPOSITIONS_MAXIMUM)
                .map(compte -> new IntervenantPropose(compte.identifiant(), compte.nomAffichage()))
                .toList();
    }

    private static void exigerUnEcranQuiNommeLePersonnel(ContexteAutorisation contexte) {
        boolean autorise = contexte.possedePermission(GERER_LES_RATTACHEMENTS,
                        Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION)
                || contexte.possedePermission(ADMINISTRER_L_EXERCICE, Role.ROLE_TS_ADMINISTRATION);
        if (!autorise) {
            throw new AccesRefuse("refus.domaine.partage.permission-requise-absente",
                    "Permission requise absente : {{permission}}",
                    ParametreDeRefus.texte("permission", GERER_LES_RATTACHEMENTS));
        }
    }

    private static boolean duPersonnel(CompteUtilisateur compte) {
        return compte.roles().stream().anyMatch(role -> !HORS_DU_PERSONNEL.contains(role));
    }

    private static String sansAccent(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
