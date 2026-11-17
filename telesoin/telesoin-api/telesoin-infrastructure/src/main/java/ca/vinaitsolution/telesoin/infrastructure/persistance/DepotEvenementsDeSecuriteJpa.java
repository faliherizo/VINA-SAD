package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.securite.DepotEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.InscriptionAuRegistre;
import ca.vinaitsolution.telesoin.domain.securite.RapportPostEvenement;
import ca.vinaitsolution.telesoin.domain.securite.Signalement;
import ca.vinaitsolution.telesoin.domain.securite.SuitesDeLEvenement;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.EvenementSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.InscriptionSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.RapportSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.SignalementSecuriteJpa;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA du registre des événements de sécurité (FONC-S08) : chaque écriture est une insertion
 * ({@code persist}), jamais une fusion — une ligne qui existerait déjà fait échouer l'écriture au lieu
 * d'être réécrite.
 */
@Repository
public class DepotEvenementsDeSecuriteJpa implements DepotEvenementsDeSecurite {

    @PersistenceContext
    private EntityManager gestionnaire;

    private final RepositoriesDeSecurite.EvenementsSecurite evenements;
    private final RepositoriesDeSecurite.SignalementsSecurite signalements;
    private final RepositoriesDeSecurite.InscriptionsSecurite inscriptions;
    private final RepositoriesDeSecurite.RapportsSecurite rapports;

    public DepotEvenementsDeSecuriteJpa(RepositoriesDeSecurite.EvenementsSecurite evenements,
                                        RepositoriesDeSecurite.SignalementsSecurite signalements,
                                        RepositoriesDeSecurite.InscriptionsSecurite inscriptions,
                                        RepositoriesDeSecurite.RapportsSecurite rapports) {
        this.evenements = evenements;
        this.signalements = signalements;
        this.inscriptions = inscriptions;
        this.rapports = rapports;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvenementDeSecurite> de(IdentifiantEtablissement etablissement) {
        return assembler(evenements.findByEtablissementOrderByOuvertADesc(etablissement.code()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvenementDeSecurite> tous() {
        return assembler(evenements.findAllByOrderByOuvertADesc());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EvenementDeSecurite> de(IdentifiantEtablissement etablissement, UUID evenement) {
        return evenements.findByIdentifiantAndEtablissement(evenement, etablissement.code())
                .map(ligne -> assembler(List.of(ligne)).getFirst());
    }

    @Override
    @Transactional
    public void ouvrir(EvenementDeSecurite evenement) {
        gestionnaire.persist(new EvenementSecuriteJpa(evenement));
    }

    @Override
    @Transactional
    public void signaler(UUID evenement, Signalement signalement) {
        gestionnaire.persist(new SignalementSecuriteJpa(evenement, signalement));
    }

    @Override
    @Transactional
    public void inscrire(UUID evenement, InscriptionAuRegistre inscription) {
        gestionnaire.persist(new InscriptionSecuriteJpa(evenement, inscription));
    }

    @Override
    @Transactional
    public void rapporter(UUID evenement, RapportPostEvenement rapport) {
        gestionnaire.persist(new RapportSecuriteJpa(evenement, rapport));
    }

    /* Quatre lectures pour tout le lot, non quatre par événement. */
    private List<EvenementDeSecurite> assembler(List<EvenementSecuriteJpa> lignes) {
        List<UUID> identifiants = lignes.stream().map(EvenementSecuriteJpa::identifiant).toList();
        Map<UUID, Signalement> signales = signalements.findByEvenementIn(identifiants).stream()
                .collect(Collectors.toMap(SignalementSecuriteJpa::evenement, SignalementSecuriteJpa::versDomaine));
        Map<UUID, RapportPostEvenement> rapportes = rapports.findByEvenementIn(identifiants).stream()
                .collect(Collectors.toMap(RapportSecuriteJpa::evenement, RapportSecuriteJpa::versDomaine));
        Map<UUID, List<InscriptionAuRegistre>> inscrites = inscriptions.findByEvenementInOrderByInscriteA(identifiants)
                .stream().collect(Collectors.groupingBy(InscriptionSecuriteJpa::evenement,
                        Collectors.mapping(InscriptionSecuriteJpa::versDomaine, Collectors.toList())));
        Function<EvenementSecuriteJpa, EvenementDeSecurite> versDomaine = ligne -> ligne.versDomaine(
                new SuitesDeLEvenement(signales.get(ligne.identifiant()),
                        inscrites.getOrDefault(ligne.identifiant(), List.of()), rapportes.get(ligne.identifiant())));
        return lignes.stream().map(versDomaine).toList();
    }
}
