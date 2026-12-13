package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Collator;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le journal des messages d'interface (critères 19.4, 19.5 et 19.12, ADR-0063, Liquibase 107; ADR-0229, ADR-0259), en
 * ajout seul : la provenance est unique en base, et une consignation concurrente du même message est écartée sans
 * erreur — le perdant de la course le sait, et devient un doublon.
 *
 * <p>Le bilan des flux se compte en base, en HQL portable; seuls l'arrondi des délais et l'ordre des flux se font ici :
 * la moyenne et le maximum, en millisecondes, s'arrondissent au plus proche ({@code HALF_UP}, les délais retenus étant
 * positifs), et les flux se rangent selon l'ordre alphabétique français — rangés en base, ils suivraient la collation
 * de chaque SGBD.
 */
@Repository
public class DepotMessagesDInterfaceJpa implements DepotMessagesDInterface {

    private static final BigDecimal NANOSECONDES_PAR_MILLISECONDE = BigDecimal.valueOf(1_000_000);

    private final MessagesDInterfaceRepository messages;
    private final TraitementsDeMessageRepository traitements;

    public DepotMessagesDInterfaceJpa(MessagesDInterfaceRepository messages,
                                      TraitementsDeMessageRepository traitements) {
        this.messages = messages;
        this.traitements = traitements;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageDInterface> parProvenance(ContexteAutorisation contexte, String flux, String source,
                                                     String identifiantDeMessage) {
        return messages.parProvenance(contexte.etablissement().code(), flux, source, identifiantDeMessage)
                .map(lu -> avecSesTraitements(contexte, List.of(lu)).getFirst());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageDInterface> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return messages.parIdentifiant(contexte.etablissement().code(), identifiant)
                .map(lu -> avecSesTraitements(contexte, List.of(lu)).getFirst());
    }

    @Override
    @Transactional
    public boolean consigner(MessageDInterface message, byte[] contenuChiffre) {
        if (messages.consigner(message, contenuChiffre) == 0) {
            return false;
        }
        traitements.save(TraitementDeMessageJpa.de(message, 1));
        return true;
    }

    @Override
    @Transactional
    public void ajouter(MessageDInterface message) {
        traitements.save(TraitementDeMessageJpa.de(message, message.traitements().size()));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] contenu(ContexteAutorisation contexte, UUID identifiant) {
        return messages.contenu(contexte.etablissement().code(), identifiant)
                .orElseThrow(() -> new EmptyResultDataAccessException(1));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDInterface> rechercher(ContexteAutorisation contexte, Recherche recherche) {
        MessagesDInterfaceRepository.Filtre filtre = new MessagesDInterfaceRepository.Filtre(
                contexte.etablissement().code(), recherche.du(), recherche.au(), recherche.flux().orElse(""),
                recherche.statut().map(StatutDeMessage::name).orElse(""));
        return avecSesTraitements(contexte, messages.rechercher(filtre, Limit.of(recherche.limite())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilanDeFlux> bilan(ContexteAutorisation contexte, Instant du, Instant au) {
        Collator francais = Collator.getInstance(Locale.CANADA_FRENCH);
        return messages.bilan(contexte.etablissement().code(), du, au).stream()
                .sorted(Comparator.comparing(MessagesDInterfaceRepository.BilanLu::flux, francais)
                        .thenComparing(MessagesDInterfaceRepository.BilanLu::flux))
                .map(DepotMessagesDInterfaceJpa::bilan).toList();
    }

    private static BilanDeFlux bilan(MessagesDInterfaceRepository.BilanLu lu) {
        Optional<Long> moyen = Optional.ofNullable(lu.sommeDesDelais())
                .map(somme -> somme.divide(BigDecimal.valueOf(lu.dates()).multiply(NANOSECONDES_PAR_MILLISECONDE), 0,
                        RoundingMode.HALF_UP).longValueExact());
        Optional<Long> maximal = Optional.ofNullable(lu.delaiMaximal()).map(nanos -> BigDecimal.valueOf(nanos)
                .divide(NANOSECONDES_PAR_MILLISECONDE, 0, RoundingMode.HALF_UP).longValueExact());
        return new BilanDeFlux(lu.flux(), DirectionDeMessage.valueOf(lu.direction()), lu.recus(), lu.traites(),
                lu.enErreur(), lu.rejetes(), lu.doublons(), lu.retenus() - lu.recus(), moyen, maximal,
                Optional.of(lu.dernier()));
    }

    /** Ces messages lus, chacun avec ses traitements dans l'ordre de leur rang. */
    private List<MessageDInterface> avecSesTraitements(ContexteAutorisation contexte,
                                                       List<MessagesDInterfaceRepository.MessageLu> lus) {
        if (lus.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<MessageDInterface.Traitement>> parMessage = traitements
                .findByEtablissementAndMessageIdInOrderByRang(contexte.etablissement().code(),
                        lus.stream().map(MessagesDInterfaceRepository.MessageLu::identifiant).toList())
                .stream().collect(Collectors.groupingBy(TraitementDeMessageJpa::messageId, LinkedHashMap::new,
                        Collectors.mapping(TraitementDeMessageJpa::versDomaine, Collectors.toList())));
        return lus.stream().map(lu -> lu.versDomaine(parMessage.get(lu.identifiant()))).toList();
    }
}
