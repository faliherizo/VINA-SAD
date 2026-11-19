package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.Rupture;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.journal.VerificationDeLaChaine;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;

/**
 * FONC-S02 (ADR-0013) — l'établissement vérifie lui-même que son journal n'a pas été altéré.
 *
 * <p>La chaîne est relue par lots, dans l'ordre des rangs, jusqu'à sa fin ou jusqu'à la première
 * rupture. L'empreinte de tête est rendue : notée hors de la plateforme, elle rend décelable même
 * une réécriture complète de la chaîne par quelqu'un qui aurait la main sur la base.
 *
 * <p>Non journalisée, délibérément : la vérification ne révèle aucun accès ni aucun dossier, et
 * l'écran du journal la déclenche à chaque affichage — la tracer noierait le journal sous ses
 * propres relectures.
 */
public class VerifierLIntegriteDuJournal {

    static final int TAILLE_DU_LOT = 500;

    private final ChaineDuJournal chaine;
    private final FonctionDEmpreinte fonction;
    private final RegistreDesAncres ancres;

    public VerifierLIntegriteDuJournal(ChaineDuJournal chaine, FonctionDEmpreinte fonction, RegistreDesAncres ancres) {
        this.chaine = chaine;
        this.fonction = fonction;
        this.ancres = ancres;
    }

    /**
     * @param entreesAnterieures entrées consignées avant la mise en place du scellement : présentes,
     *                           mais que rien ne permet de vérifier
     * @param rupture            premier endroit où la chaîne ne se vérifie plus; absent si intègre
     * @param entreesEpurees     rang de l'ancre : entrées retirées du début de la chaîne par l'épuration
     *                           selon le calendrier de conservation (ADR-0036), la vérification repartant
     *                           de l'empreinte de la dernière retirée
     */
    public record VueIntegrite(boolean integre, long entreesVerifiees, long entreesAnterieures,
                               String empreinteDeTete, VueRupture rupture, long entreesEpurees) {
    }

    public record VueRupture(long rang, String motif, String libelleMotif, Instant survenuA) {
    }

    public VueIntegrite executer(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.journal.consulter", Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_PILOTAGE);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        TeteDeChaine ancre = ancres.ancre(etablissement);
        VerificationDeLaChaine verification = new VerificationDeLaChaine(fonction, ancre);
        parcourir(etablissement, verification, ancre.rang());
        verification.conclure(chaine.tete(etablissement));
        VueRupture rupture = verification.rupture().map(VerifierLIntegriteDuJournal::versVue).orElse(null);
        return new VueIntegrite(rupture == null, verification.entreesVerifiees(),
                chaine.entreesAnterieuresAuScellement(etablissement),
                verification.derniereVerifiee().empreinte().valeur(), rupture, ancre.rang());
    }

    private void parcourir(IdentifiantEtablissement etablissement, VerificationDeLaChaine verification, long depuis) {
        long apres = depuis;
        List<MaillonDuJournal> lot;
        do {
            lot = chaine.maillons(etablissement, apres, TAILLE_DU_LOT);
            for (MaillonDuJournal maillon : lot) {
                if (!verification.examiner(maillon)) {
                    return;
                }
                apres = maillon.rang();
            }
        } while (lot.size() == TAILLE_DU_LOT);
    }

    private static VueRupture versVue(Rupture rupture) {
        return new VueRupture(rupture.rang(), rupture.motif().name(), rupture.motif().libelle(),
                rupture.survenuAEventuel().orElse(null));
    }
}
