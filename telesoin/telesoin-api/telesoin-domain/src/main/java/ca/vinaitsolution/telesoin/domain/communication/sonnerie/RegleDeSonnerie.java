package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;

/**
 * Qui sonne, et quand (US-634, ADR-0251).
 *
 * <p><strong>Quand.</strong> Un appel ouvert sonne; tout autre état le fait taire — quelqu'un a répondu ailleurs, ou
 * l'appel est clos. Sans « taire », le téléphone du proche sonnerait encore après que l'usager eut décroché.
 *
 * <p><strong>Qui.</strong> Jamais l'appelant lui-même. L'usager du dossier, toujours; un proche, seulement s'il tient
 * à cet instant un consentement actif de consultation sur ce dossier dans cet établissement — relu à chaque sonnerie,
 * pour qu'un accès retiré cesse aussitôt de faire sonner.
 */
public final class RegleDeSonnerie {

    private RegleDeSonnerie() {
    }

    /**
     * Seul le côté du domicile inscrit un téléphone à la sonnerie : l'équipe répond depuis son poste, où la sonnerie
     * passe par la voie temps réel.
     */
    public static void exigerLeDomicile(ContexteAutorisation contexte) {
        if (!contexte.possedeUnDes(Role.ROLE_TS_USAGER, Role.ROLE_TS_PROCHE, Role.ROLE_TS_MILIEU_VIE)) {
            throw new AccesRefuse("refus.domaine.communication.sonnerie-reservee-au-domicile",
                    "La sonnerie par notification poussée sert l'usager et ses proches; l'équipe répond depuis son poste.");
        }
    }

    public static SignalDeSonnerie.Geste geste(EtatAppel etat) {
        return etat == EtatAppel.OUVERT ? SignalDeSonnerie.Geste.SONNER : SignalDeSonnerie.Geste.TAIRE;
    }

    /**
     * @param consentements ceux dont bénéficie la personne qui a inscrit l'appareil, actifs ou non
     */
    public static boolean admet(AppareilDeSonnerie appareil, String appelant, List<Consentement> consentements,
                                Instant maintenant) {
        if (appareil.utilisateur().equals(appelant)) {
            return false;
        }
        return appareil.estCeluiDeLUsager() || consentements.stream()
                .filter(consentement -> consentement.usager().equals(appareil.usager()))
                .filter(consentement -> consentement.etablissement().equals(appareil.etablissement()))
                .filter(consentement -> consentement.beneficiaire().equals(appareil.utilisateur()))
                .anyMatch(consentement -> consentement.autoriseLaConsultationA(maintenant));
    }
}
