package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des mandats confiés aux partenaires, de leurs messages et de leurs signalements (critères 8.2 à 8.5;
 * ADR-0047, Liquibase 092; ADR-0229). Un mandat reçoit sa fin, un signalement sa prise en charge, une fois, sous
 * condition; les messages s'ajoutent. Un message ou un signalement prend l'établissement et l'usager de son mandat :
 * sous un mandat que la portée ne voit pas, rien ne s'écrit.
 */
@Repository
public class DepotMandatsJpa implements DepotMandats {

    private final MandatsRepository mandats;
    private final MessagesDeMandatsRepository messages;
    private final SignalementsRepository signalements;

    public DepotMandatsJpa(MandatsRepository mandats, MessagesDeMandatsRepository messages,
                           SignalementsRepository signalements) {
        this.mandats = mandats;
        this.messages = messages;
        this.signalements = signalements;
    }

    @Override
    @Transactional
    public void confier(Mandat mandat) {
        mandats.saveAndFlush(MandatJpa.de(mandat));
    }

    @Override
    @Transactional
    public boolean terminer(Mandat termine) {
        return mandats.terminer(termine.etablissement().code(), termine.identifiant(), termine.fin().orElseThrow())
                == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Mandat> mandat(ContexteAutorisation contexte, UUID identifiant) {
        return mandats.findByEtablissementAndIdentifiant(contexte.etablissement().code(), identifiant)
                .map(MandatJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Mandat> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return mandats.findByEtablissementAndPartenaireOrderByConfieLeDescIdentifiantAsc(
                contexte.etablissement().code(), partenaire).stream().map(MandatJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Mandat> desEquipes(ContexteAutorisation contexte, PorteeDeLecture portee) {
        String etablissement = contexte.etablissement().code();
        List<MandatJpa> lus = portee.limiteeAuxEquipes()
                ? mandats.findByEtablissementAndEquipeInOrderByConfieLeDescIdentifiantAsc(etablissement,
                        ClauseInJamaisVide.ouAucune(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList()))
                : mandats.findByEtablissementOrderByConfieLeDescIdentifiantAsc(etablissement);
        return lus.stream().map(MandatJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void ecrire(MessageDeMandat message) {
        mandats.findById(message.mandat()).ifPresent(mandat ->
                messages.saveAndFlush(MessageDeMandatJpa.de(mandat, message)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDeMandat> messages(ContexteAutorisation contexte, Collection<UUID> mandats) {
        return messages.findByEtablissementAndMandatInOrderByEcritLeAscIdentifiantAsc(contexte.etablissement().code(),
                ClauseInJamaisVide.ouAucune(mandats)).stream().map(MessageDeMandatJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void signaler(Signalement signalement) {
        mandats.findById(signalement.mandat()).ifPresent(mandat ->
                signalements.saveAndFlush(SignalementJpa.de(mandat, signalement)));
    }

    @Override
    @Transactional
    public boolean prendreEnCharge(Signalement pris) {
        return signalements.prendreEnCharge(pris.identifiant(), pris.priseEnCharge().orElseThrow()) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Signalement> signalement(ContexteAutorisation contexte, UUID identifiant) {
        return signalements.findByEtablissementAndIdentifiant(contexte.etablissement().code(), identifiant)
                .map(SignalementJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Signalement> signalements(ContexteAutorisation contexte, Collection<UUID> mandats) {
        return signalements.findByEtablissementAndMandatInOrderBySignaleLeDescIdentifiantAsc(
                contexte.etablissement().code(), ClauseInJamaisVide.ouAucune(mandats)).stream()
                .map(SignalementJpa::versDomaine).toList();
    }
}
