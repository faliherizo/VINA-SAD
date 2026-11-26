package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.journal.VerificationDesAncrages;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;

/**
 * Devis 16.14 (ADR-0115) — l'établissement confronte son journal aux témoins du coffre externe, que nul compte de la
 * plateforme ne peut modifier ni retirer avant l'échéance de leur verrou.
 *
 * <p>Non journalisée, comme la vérification de la chaîne ({@link VerifierLIntegriteDuJournal}) : elle ne révèle aucun
 * accès ni aucun dossier.
 */
public class VerifierLesAncragesDuJournal {

    static final int TAILLE_DU_LOT = 500;

    private final CoffreDesAncrages coffre;
    private final ChaineDuJournal chaine;
    private final RegistreDesAncres ancres;

    public VerifierLesAncragesDuJournal(CoffreDesAncrages coffre, ChaineDuJournal chaine, RegistreDesAncres ancres) {
        this.coffre = coffre;
        this.chaine = chaine;
        this.ancres = ancres;
    }

    /** Issue de la confrontation : une panne ou une absence de coffre ne se confond jamais avec une concordance. */
    public enum Etat {
        NON_CONFIGURE,
        INJOIGNABLE,
        AUCUN_TEMOIN,
        CONCORDANT,
        DISCORDANT
    }

    public record VueEcart(long rang, String motif, String libelle) {
    }

    /** @param dernierRang rang le plus élevé qu'un témoin atteste; zéro s'il n'en est aucun */
    public record VueAncrages(Etat etat, int temoinsDeTete, int temoinsDEpuration, long dernierRang,
                              List<VueEcart> ecarts) {

        static VueAncrages sansTemoin(Etat etat) {
            return new VueAncrages(etat, 0, 0, 0, List.of());
        }
    }

    public VueAncrages executer(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.journal.consulter", Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_PILOTAGE);
        if (!coffre.estConfigure()) {
            return VueAncrages.sansTemoin(Etat.NON_CONFIGURE);
        }
        IdentifiantEtablissement etablissement = contexte.etablissement();
        try {
            return confronter(etablissement, coffre.deposes(etablissement));
        } catch (CoffreDesAncragesInjoignable injoignable) {
            return VueAncrages.sansTemoin(Etat.INJOIGNABLE);
        }
    }

    private VueAncrages confronter(IdentifiantEtablissement etablissement, List<AncrageDuJournal> temoins) {
        if (temoins.isEmpty()) {
            return VueAncrages.sansTemoin(Etat.AUCUN_TEMOIN);
        }
        TeteDeChaine ancre = ancres.ancre(etablissement);
        VerificationDesAncrages verification = new VerificationDesAncrages(temoins, ancre);
        parcourir(etablissement, verification, ancre.rang());
        List<VueEcart> ecarts = verification.conclure().stream()
                .map(ecart -> new VueEcart(ecart.rang(), ecart.motif().name(), ecart.motif().libelle())).toList();
        return new VueAncrages(ecarts.isEmpty() ? Etat.CONCORDANT : Etat.DISCORDANT,
                compter(temoins, NatureDAncrage.TETE), compter(temoins, NatureDAncrage.EPURATION),
                temoins.stream().mapToLong(temoin -> temoin.temoin().rang()).max().orElseThrow(), ecarts);
    }

    private void parcourir(IdentifiantEtablissement etablissement, VerificationDesAncrages verification, long depuis) {
        long apres = depuis;
        List<MaillonDuJournal> lot;
        do {
            lot = chaine.maillons(etablissement, apres, TAILLE_DU_LOT);
            for (MaillonDuJournal maillon : lot) {
                verification.examiner(maillon);
                apres = maillon.rang();
            }
        } while (lot.size() == TAILLE_DU_LOT);
    }

    private static int compter(List<AncrageDuJournal> temoins, NatureDAncrage nature) {
        return (int) temoins.stream().filter(temoin -> temoin.nature() == nature).count();
    }
}
