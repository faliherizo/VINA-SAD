package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReceptionRefuse;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Locale;

/**
 * FONC-S05 — l'organisme accuse réception de son paquet de fin de contrat.
 *
 * <p>Sans session, délibérément : l'établissement est en clôture, et seul un établissement actif ouvre
 * des sessions (DYN-SA-02). Rouvrir des sessions pour un accusé rouvrirait l'accès à tout le reste.
 * L'accès est accordé par une preuve de possession : l'empreinte SHA-256 de l'archive, que seul qui
 * détient le paquet remis peut recalculer. Elle ne figure pas dans l'archive (une archive ne contient
 * pas sa propre empreinte), et deux cent cinquante-six bits ne se devinent pas; hors de l'organisme,
 * seule l'exploitation, qui l'a produite, la connaît.
 *
 * <p>Toute erreur rend le même refus ({@link AccuseDeReceptionRefuse}) : un appel anonyme ne doit
 * rien apprendre de l'état d'un établissement.
 */
public class AccuserReceptionDeFinDeContrat {

    private final DepotFinsDeContrat finsDeContrat;
    private final Horodatage horodatage;

    public AccuserReceptionDeFinDeContrat(DepotFinsDeContrat finsDeContrat, Horodatage horodatage) {
        this.finsDeContrat = finsDeContrat;
        this.horodatage = horodatage;
    }

    /** @param empreinte empreinte recalculée par l'organisme, en hexadécimal, casse indifférente */
    public record Accuse(String etablissement, String empreinte, String signataire, String fonction) {
    }

    public VueFinDeContrat.VueAccuse accuser(Accuse accuse) {
        FinDeContrat fin = finsDeContrat.de(etablissement(accuse.etablissement()))
                .orElseThrow(AccuseDeReceptionRefuse::new);
        FinDeContrat accusee = fin.accuser(empreinte(accuse.empreinte()), accuse.signataire(), accuse.fonction(),
                horodatage.maintenant());
        finsDeContrat.enregistrer(accusee);
        return VueFinDeContrat.VueAccuse.de(accusee.etablissement().code(), accusee.accuse().orElseThrow());
    }

    private static IdentifiantEtablissement etablissement(String code) {
        if (code == null || code.isBlank()) {
            throw new AccuseDeReceptionRefuse();
        }
        return new IdentifiantEtablissement(code);
    }

    /** Une empreinte copiée d'un utilitaire arrive souvent en majuscules, ou entourée d'espaces. */
    private static Empreinte empreinte(String saisie) {
        if (saisie == null || !saisie.strip().matches("[0-9A-Fa-f]{64}")) {
            throw new AccuseDeReceptionRefuse();
        }
        return new Empreinte(saisie.strip().toLowerCase(Locale.ROOT));
    }
}
