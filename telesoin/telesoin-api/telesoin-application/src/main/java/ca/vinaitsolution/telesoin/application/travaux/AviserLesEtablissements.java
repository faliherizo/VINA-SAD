package ca.vinaitsolution.telesoin.application.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.IssueDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.MessageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Devis 14.8 (ADR-0187) — l'avis part aux contacts de chaque établissement que les travaux touchent, et chaque envoi
 * laisse sa trace : remis, refusé par le relais, non tenté faute de relais, ou impossible faute de contact déclaré.
 *
 * <p>Toute la plateforme veut dire chaque établissement inscrit et non clôturé : un établissement en préparation
 * prépare sa mise en service avec la plateforme, et doit savoir quand elle sera indisponible.
 */
public class AviserLesEtablissements {

    private final DepotEtablissements etablissements;
    private final DepotContacts contacts;
    private final CourrierDesTravaux courrier;
    private final RegistreDesAvisDeTravaux registre;
    private final Clock horloge;

    public AviserLesEtablissements(Sources sources, CourrierDesTravaux courrier, RegistreDesAvisDeTravaux registre,
                                   Clock horloge) {
        this.etablissements = sources.etablissements();
        this.contacts = sources.contacts();
        this.courrier = courrier;
        this.registre = registre;
        this.horloge = horloge;
    }

    /** Le registre des établissements et leurs contacts, d'où l'avis tire ses destinataires. */
    public record Sources(DepotEtablissements etablissements, DepotContacts contacts) {
    }

    public void aviser(FenetreDeTravaux fenetre, NatureDeLAvis nature) {
        boolean relais = courrier.estDisponible();
        List<AvisDeTravaux> avis = new ArrayList<>();
        for (Etablissement etablissement : touches(fenetre)) {
            avis.addAll(aviser(etablissement, new Envoi(fenetre, nature, relais)));
        }
        registre.consigner(avis);
    }

    private record Envoi(FenetreDeTravaux fenetre, NatureDeLAvis nature, boolean relais) {
    }

    private List<AvisDeTravaux> aviser(Etablissement etablissement, Envoi envoi) {
        IdentifiantEtablissement code = etablissement.identifiant();
        List<ContactDEtablissement> destinataires = contacts.de(code).contacts();
        if (destinataires.isEmpty()) {
            return List.of(trace(envoi, code, null, IssueDeLAvis.SANS_CONTACT));
        }
        return destinataires.stream().map(contact -> trace(envoi, code, contact.courriel(),
                issue(envoi, etablissement, contact))).toList();
    }

    private IssueDeLAvis issue(Envoi envoi, Etablissement etablissement, ContactDEtablissement contact) {
        if (!envoi.relais()) {
            return IssueDeLAvis.SANS_RELAIS;
        }
        MessageDeTravaux message = new MessageDeTravaux(new MessageDeTravaux.Destinataire(etablissement.nom(),
                contact.nom(), contact.courriel()), envoi.nature(), envoi.fenetre());
        return courrier.envoyer(message) ? IssueDeLAvis.REMIS : IssueDeLAvis.NON_REMIS;
    }

    private AvisDeTravaux trace(Envoi envoi, IdentifiantEtablissement code, String courriel, IssueDeLAvis issue) {
        return new AvisDeTravaux(envoi.fenetre().identifiant(), code, courriel, envoi.nature(),
                new AvisDeTravaux.Envoi(issue, horloge.instant()));
    }

    private List<Etablissement> touches(FenetreDeTravaux fenetre) {
        return etablissements.tous().stream()
                .filter(etablissement -> etablissement.etat() != EtatDuTenant.CLOTURE)
                .filter(etablissement -> fenetre.annonce().portee().touche(etablissement.identifiant()))
                .toList();
    }
}
