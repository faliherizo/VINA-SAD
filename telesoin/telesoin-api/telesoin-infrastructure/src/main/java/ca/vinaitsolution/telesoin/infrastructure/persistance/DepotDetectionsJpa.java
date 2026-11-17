package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.securite.DepotDetections;
import ca.vinaitsolution.telesoin.domain.securite.Detection;
import ca.vinaitsolution.telesoin.domain.securite.Qualification;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.DetectionSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.QualificationSecuriteJpa;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des détections et de leur qualification (FONC-S08) : insertions seulement. */
@Repository
public class DepotDetectionsJpa implements DepotDetections {

    @PersistenceContext
    private EntityManager gestionnaire;

    private final RepositoriesDeSecurite.DetectionsSecurite detections;
    private final RepositoriesDeSecurite.QualificationsSecurite qualifications;

    public DepotDetectionsJpa(RepositoriesDeSecurite.DetectionsSecurite detections,
                              RepositoriesDeSecurite.QualificationsSecurite qualifications) {
        this.detections = detections;
        this.qualifications = qualifications;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Detection> aQualifier() {
        return detections.aQualifier().stream().map(ligne -> ligne.versDomaine(null)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Detection> releveesDepuis(IdentifiantEtablissement etablissement, Instant depuis) {
        return assembler(detections.findByEtablissementAndReleveAAfter(etablissement.code(), depuis));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Detection> de(IdentifiantEtablissement etablissement, UUID detection) {
        return detections.findByIdentifiantAndEtablissement(detection, etablissement.code())
                .map(ligne -> assembler(List.of(ligne)).getFirst());
    }

    @Override
    @Transactional
    public void proposer(Detection detection) {
        gestionnaire.persist(new DetectionSecuriteJpa(detection));
    }

    @Override
    @Transactional
    public void qualifier(UUID detection, Qualification qualification) {
        gestionnaire.persist(new QualificationSecuriteJpa(detection, qualification));
    }

    private List<Detection> assembler(List<DetectionSecuriteJpa> lignes) {
        Map<UUID, Qualification> qualifiees = qualifications
                .findByDetectionIn(lignes.stream().map(DetectionSecuriteJpa::identifiant).toList()).stream()
                .collect(Collectors.toMap(QualificationSecuriteJpa::detection, QualificationSecuriteJpa::versDomaine));
        return lignes.stream().map(ligne -> ligne.versDomaine(qualifiees.get(ligne.identifiant()))).toList();
    }
}
