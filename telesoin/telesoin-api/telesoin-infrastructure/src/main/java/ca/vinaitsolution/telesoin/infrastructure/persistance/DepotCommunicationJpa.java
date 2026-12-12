package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.Conversation;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance de la messagerie et des notifications. */
@Repository
public class DepotCommunicationJpa implements DepotCommunication {

    private final Repositories.MessageRepository messages;
    private final Repositories.EnvoiNotificationRepository envois;

    public DepotCommunicationJpa(Repositories.MessageRepository messages,
                                 Repositories.EnvoiNotificationRepository envois) {
        this.messages = messages;
        this.envois = envois;
    }

    @Override
    @Transactional
    public void enregistrerMessage(Message message) {
        MessageJpa entite = messages.findById(message.identifiant()).orElseGet(MessageJpa::new);
        entite.setId(message.identifiant());
        entite.setUsagerId(message.usager().valeur());
        entite.setEtablissement(message.etablissement().code());
        entite.setAuteur(message.auteur());
        entite.setRoleAuteur(message.roleAuteur());
        entite.setContenu(message.contenu());
        entite.setEnvoyeA(message.envoyeA());
        entite.setLuA(message.luA());
        messages.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Message> fil(ContexteAutorisation contexte, IdentifiantUsager usager,
                             Pagination pagination) {
        var resultat = messages.findByUsagerIdAndEtablissementOrderByEnvoyeADesc(
                usager.valeur(), contexte.etablissement().code(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

        return Page.de(resultat.getContent().stream().map(DepotCommunicationJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Message> messagesNonLus(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return messages.findByUsagerIdAndEtablissementAndLuAIsNull(usager.valeur(),
                        contexte.etablissement().code())
                .stream().map(DepotCommunicationJpa::versDomaine).toList();
    }

    /**
     * Fils de l'établissement, du plus récemment actif au plus ancien.
     *
     * <p>Deux interrogations par fil au lieu d'une jointure : l'agrégation compte, puis le dernier
     * message donne l'aperçu. Sur les cinquante fils que l'écran présente au plus, c'est
     * imperceptible, et une jointure latérale se lirait moins bien qu'elle ne se paierait.
     */
    @Override
    @Transactional(readOnly = true)
    public List<Conversation> conversations(ContexteAutorisation contexte, String lecteur,
                                            PorteeDeLecture portee, int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        Message.RoleAuteur titreDuLecteur = Message.RoleAuteur.de(contexte);
        // Les titres de l'autre côté du fil : seuls leurs messages sont à lire pour ce lecteur (US-633).
        List<Message.RoleAuteur> aLire = Arrays.stream(Message.RoleAuteur.values())
                .filter(titre -> titre.estLUsagerOuSonProche() != titreDuLecteur.estLUsagerOuSonProche())
                .toList();
        return messages.resumerLesFils(contexte.etablissement().code(), lecteur, aLire, visible.limitee(),
                        visible.equipes(), Limit.of(limite))
                .stream()
                .map(resume -> {
                    MessageJpa dernier = messages
                            .findFirstByUsagerIdAndEtablissementOrderByEnvoyeADesc(
                                    resume.getUsagerId(), contexte.etablissement().code())
                            .orElse(null);
                    return new Conversation(
                            new IdentifiantUsager(resume.getUsagerId()),
                            (int) resume.getNonLus(),
                            resume.getDernierMessageA(),
                            dernier == null ? null : dernier.getAuteur(),
                            dernier == null ? null : dernier.getContenu());
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Message> message(ContexteAutorisation contexte, UUID identifiant) {
        return messages.findByIdAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotCommunicationJpa::versDomaine);
    }

    @Override
    @Transactional
    public void consignerEnvoi(EnvoiNotification envoi) {
        EnvoiNotificationJpa entite = new EnvoiNotificationJpa();
        entite.setId(envoi.identifiant());
        entite.setUsagerId(envoi.usager().valeur());
        entite.setEtablissement(envoi.etablissement().code());
        entite.setCanal(envoi.canal());
        entite.setDestinataire(envoi.destinataire());
        entite.setMessage(envoi.message());
        entite.setContientDuClinique(envoi.contientDuClinique());
        entite.setEmisA(envoi.emisA());
        entite.setRemis(envoi.remis());
        entite.setOccurrenceId(envoi.occurrence());
        envois.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> occurrencesDejaRappelees(IdentifiantUsager usager, Instant depuis) {
        return envois.occurrencesRappelees(usager.valeur(), depuis);
    }

    private static Message versDomaine(MessageJpa entite) {
        return new Message(entite.getId(), new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getAuteur(),
                entite.getRoleAuteur(), entite.getContenu(), entite.getEnvoyeA(), entite.getLuA());
    }
}
