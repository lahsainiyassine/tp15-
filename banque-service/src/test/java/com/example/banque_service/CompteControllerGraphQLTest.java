package com.example.banque_service;

import com.example.banque_service.entities.TypeCompte;
import com.example.banque_service.entities.TypeTransaction;
import com.example.banque_service.repositories.CompteRepository;
import com.example.banque_service.repositories.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.ExecutionGraphQlService;
import org.springframework.graphql.test.tester.ExecutionGraphQlServiceTester;
import org.springframework.graphql.test.tester.GraphQlTester;

@SpringBootTest
class CompteControllerGraphQLTest {

    @Autowired
    private ExecutionGraphQlService executionGraphQlService;

    @Autowired
    private CompteRepository compteRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    private GraphQlTester graphQlTester;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        compteRepository.deleteAll();
        graphQlTester = ExecutionGraphQlServiceTester.create(executionGraphQlService);
    }

    @Test
    void testSaveCompteWithSlashDateAndQueries() {
        graphQlTester.document("""
                mutation {
                    saveCompte(compte: {
                        solde: 2000.0,
                        dateCreation: "2024/11/18",
                        type: COURANT
                    }) {
                        id
                        solde
                        type
                    }
                }
                """)
                .execute()
                .path("saveCompte.solde").entity(Double.class).isEqualTo(2000.0)
                .path("saveCompte.type").entity(TypeCompte.class).isEqualTo(TypeCompte.COURANT);

        graphQlTester.document("""
                query {
                    allComptes {
                        id
                        solde
                        dateCreation
                        type
                    }
                }
                """)
                .execute()
                .path("allComptes").entityList(Object.class).hasSize(1);

        graphQlTester.document("""
                query {
                    totalSolde {
                        count
                        sum
                        average
                    }
                }
                """)
                .execute()
                .path("totalSolde.count").entity(Integer.class).isEqualTo(1)
                .path("totalSolde.sum").entity(Double.class).isEqualTo(2000.0)
                .path("totalSolde.average").entity(Double.class).isEqualTo(2000.0);
    }

    @Test
    void testSaveCompteWithIsoDate() {
        graphQlTester.document("""
                mutation {
                    saveCompte(compte: {
                        solde: 1500.0,
                        dateCreation: "2024-11-18",
                        type: EPARGNE
                    }) {
                        id
                        solde
                        dateCreation
                        type
                    }
                }
                """)
                .execute()
                .path("saveCompte.solde").entity(Double.class).isEqualTo(1500.0)
                .path("saveCompte.type").entity(TypeCompte.class).isEqualTo(TypeCompte.EPARGNE);
    }

    @Test
    void testCompteByIdAndNotFoundError() {
        Long id = graphQlTester.document("""
                mutation {
                    saveCompte(compte: {
                        solde: 3000.0,
                        dateCreation: "2024/11/17",
                        type: EPARGNE
                    }) {
                        id
                    }
                }
                """)
                .execute()
                .path("saveCompte.id").entity(Long.class).get();

        graphQlTester.document("""
                query($id: ID) {
                    compteById(id: $id) {
                        id
                        solde
                        type
                    }
                }
                """)
                .variable("id", id)
                .execute()
                .path("compteById.id").entity(Long.class).isEqualTo(id)
                .path("compteById.solde").entity(Double.class).isEqualTo(3000.0)
                .path("compteById.type").entity(TypeCompte.class).isEqualTo(TypeCompte.EPARGNE);

        graphQlTester.document("""
                query {
                    compteById(id: 9999) {
                        id
                    }
                }
                """)
                .execute()
                .errors()
                .expect(err -> err.getMessage() != null && err.getMessage().contains("Compte 9999 not found"));
    }

    @Test
    void testTotalSoldeWhenEmpty() {
        graphQlTester.document("""
                query {
                    totalSolde {
                        count
                        sum
                        average
                    }
                }
                """)
                .execute()
                .path("totalSolde.count").entity(Integer.class).isEqualTo(0)
                .path("totalSolde.sum").entity(Double.class).isEqualTo(0.0)
                .path("totalSolde.average").entity(Double.class).isEqualTo(0.0);
    }

    @Test
    void testTransactionsFlowAndStats() {
        Long compteId = graphQlTester.document("""
                mutation {
                    saveCompte(compte: {
                        solde: 1000.0,
                        dateCreation: "2024/11/18",
                        type: COURANT
                    }) {
                        id
                    }
                }
                """)
                .execute()
                .path("saveCompte.id").entity(Long.class).get();

        graphQlTester.document("""
                mutation($compteId: ID) {
                    addTransaction(transaction: {
                        compteId: $compteId,
                        montant: 500.0,
                        date: "2024/11/18",
                        type: DEPOT
                    }) {
                        id
                        montant
                        type
                        compte {
                            id
                            solde
                        }
                    }
                }
                """)
                .variable("compteId", compteId)
                .execute()
                .path("addTransaction.montant").entity(Double.class).isEqualTo(500.0)
                .path("addTransaction.type").entity(TypeTransaction.class).isEqualTo(TypeTransaction.DEPOT)
                .path("addTransaction.compte.solde").entity(Double.class).isEqualTo(1500.0);

        graphQlTester.document("""
                mutation($compteId: ID) {
                    addTransaction(transaction: {
                        compteId: $compteId,
                        montant: 200.0,
                        date: "2024-11-19",
                        type: RETRAIT
                    }) {
                        id
                        montant
                        type
                        compte {
                            id
                            solde
                        }
                    }
                }
                """)
                .variable("compteId", compteId)
                .execute()
                .path("addTransaction.montant").entity(Double.class).isEqualTo(200.0)
                .path("addTransaction.type").entity(TypeTransaction.class).isEqualTo(TypeTransaction.RETRAIT)
                .path("addTransaction.compte.solde").entity(Double.class).isEqualTo(1300.0);

        graphQlTester.document("""
                query($id: ID) {
                    compteTransactions(id: $id) {
                        id
                        montant
                        date
                        type
                    }
                }
                """)
                .variable("id", compteId)
                .execute()
                .path("compteTransactions").entityList(Object.class).hasSize(2);

        graphQlTester.document("""
                query {
                    allTransactions {
                        id
                        montant
                        type
                    }
                }
                """)
                .execute()
                .path("allTransactions").entityList(Object.class).hasSize(2);

        graphQlTester.document("""
                query {
                    transactionStats {
                        count
                        sumDepots
                        sumRetraits
                    }
                }
                """)
                .execute()
                .path("transactionStats.count").entity(Integer.class).isEqualTo(2)
                .path("transactionStats.sumDepots").entity(Double.class).isEqualTo(500.0)
                .path("transactionStats.sumRetraits").entity(Double.class).isEqualTo(200.0);
    }

    @Test
    void testTransactionNotFoundErrorsAndEmptyStats() {
        graphQlTester.document("""
                query {
                    transactionStats {
                        count
                        sumDepots
                        sumRetraits
                    }
                }
                """)
                .execute()
                .path("transactionStats.count").entity(Integer.class).isEqualTo(0)
                .path("transactionStats.sumDepots").entity(Double.class).isEqualTo(0.0)
                .path("transactionStats.sumRetraits").entity(Double.class).isEqualTo(0.0);

        graphQlTester.document("""
                mutation {
                    addTransaction(transaction: {
                        compteId: 9999,
                        montant: 100.0,
                        date: "2024/11/18",
                        type: DEPOT
                    }) {
                        id
                    }
                }
                """)
                .execute()
                .errors()
                .expect(err -> err.getMessage() != null && err.getMessage().contains("Compte not found"));

        graphQlTester.document("""
                query {
                    compteTransactions(id: 9999) {
                        id
                    }
                }
                """)
                .execute()
                .errors()
                .expect(err -> err.getMessage() != null && err.getMessage().contains("Compte not found"));
    }
}
