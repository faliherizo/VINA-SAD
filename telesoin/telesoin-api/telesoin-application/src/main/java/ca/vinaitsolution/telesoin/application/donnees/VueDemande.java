package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.Remise;
import ca.vinaitsolution.telesoin.domain.donnees.SituationDeLaDemande;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une demande de transmission, avec ce que le registre doit rendre visible d'un coup d'œil : le
 * délai restant, son dépassement, et la remise.
 *
 * @param remise remise faite, absente (nulle) tant que la demande attend
 */
public record VueDemande(UUID identifiant, String objet, LocalDate recueLe, LocalDate echeance,
                         String consigneePar, Instant consigneeA, SituationDeLaDemande situation,
                         long joursRestants, VueRemise remise) {

    public record VueRemise(UUID paquet, Instant remiseA, String empreinte) {

        static VueRemise de(Remise remise) {
            return new VueRemise(remise.paquet(), remise.remiseA(), remise.empreinte().valeur());
        }
    }

    static VueDemande de(DemandeDeTransmission demande, Clock horloge) {
        return new VueDemande(demande.consignation().identifiant(), demande.termes().objet(),
                demande.termes().recueLe(), demande.termes().echeance(), demande.consignation().par(),
                demande.consignation().a(), demande.situation(horloge), demande.joursRestants(horloge),
                demande.remise().map(VueRemise::de).orElse(null));
    }
}
