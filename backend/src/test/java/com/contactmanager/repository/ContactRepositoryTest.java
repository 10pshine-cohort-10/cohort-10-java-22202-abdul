package com.contactmanager.repository;

import com.contactmanager.entity.Contact;
import com.contactmanager.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ContactRepositoryTest {

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private UserRepository userRepository;

    private User createUser(String email) {
        User user = new User();
        user.setFirstName("Owner");
        user.setLastName("User");
        user.setEmail(email);
        user.setPasswordHash("$2a$10$hashed");
        return userRepository.save(user);
    }

    private void createContact(User owner, String firstName, String lastName) {
        Contact contact = new Contact();
        contact.setFirstName(firstName);
        contact.setLastName(lastName);
        contact.setUser(owner);
        contactRepository.save(contact);
    }

    @Test
    void searchMatchesFirstNameLastNameAndCombinedNameIgnoringCase() {
        User owner = createUser("owner@example.com");
        createContact(owner, "Abdul", "Haseeb");
        createContact(owner, "Sarah", "Abdul");
        createContact(owner, "John", "Doe");

        assertThat(contactRepository.searchByUserId(owner.getId(), "abdul"))
                .extracting(Contact::getLastName)
                .containsExactlyInAnyOrder("Haseeb", "Abdul");

        assertThat(contactRepository.searchByUserId(owner.getId(), "ABDUL HASEeb"))
                .extracting(Contact::getFirstName, Contact::getLastName)
                .containsExactly(tuple("Abdul", "Haseeb"));

        assertThat(contactRepository.searchByUserId(owner.getId(), "haseeb abdul"))
                .extracting(Contact::getFirstName)
                .containsExactly("Abdul");
    }

    @Test
    void searchSupportsPartialText() {
        User owner = createUser("owner@example.com");
        createContact(owner, "Abdul", "Haseeb");

        assertThat(contactRepository.searchByUserId(owner.getId(), "bdul")).hasSize(1);
        assertThat(contactRepository.searchByUserId(owner.getId(), "see")).hasSize(1);
    }

    @Test
    void paginatesContactsForOwner() {
        User owner = createUser("owner@example.com");
        createContact(owner, "Jane", "Zulu");
        createContact(owner, "John", "Alpha");
        createContact(owner, "Amy", "Mike");

        Page<Contact> firstPage = contactRepository.findByUserId(owner.getId(),
                PageRequest.of(0, 2, Sort.by(Sort.Order.asc("lastName"),
                        Sort.Order.asc("firstName"), Sort.Order.asc("id"))));

        assertThat(firstPage.getContent()).extracting(Contact::getLastName)
                .containsExactly("Alpha", "Mike");
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.isFirst()).isTrue();
        assertThat(firstPage.isLast()).isFalse();
    }

    @Test
    void paginatesSearchResultsWithTotals() {
        User owner = createUser("owner@example.com");
        createContact(owner, "Abdul", "Haseeb");
        createContact(owner, "Sarah", "Abdul");
        createContact(owner, "John", "Doe");

        Page<Contact> firstPage = contactRepository.searchPageByUserId(owner.getId(), "abdul",
                PageRequest.of(0, 1));

        assertThat(firstPage.getContent()).hasSize(1);
        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.isFirst()).isTrue();
        assertThat(firstPage.isLast()).isFalse();

        Page<Contact> secondPage = contactRepository.searchPageByUserId(owner.getId(), "abdul",
                PageRequest.of(1, 1));

        assertThat(secondPage.getContent()).hasSize(1);
        assertThat(secondPage.isLast()).isTrue();
    }

    @Test
    void searchTreatsLikeWildcardCharactersAsLiteralText() {
        User owner = createUser("owner@example.com");
        createContact(owner, "100%", "Done");
        createContact(owner, "1000", "Done");
        createContact(owner, "a_b", "Underscore");
        createContact(owner, "acb", "Underscore");

        assertThat(contactRepository.searchByUserId(owner.getId(), "%"))
                .extracting(Contact::getFirstName)
                .containsExactly("100%");
        assertThat(contactRepository.searchByUserId(owner.getId(), "_"))
                .extracting(Contact::getFirstName)
                .containsExactly("a_b");
        assertThat(contactRepository.searchByUserId(owner.getId(), "100%"))
                .extracting(Contact::getFirstName)
                .containsExactly("100%");
        assertThat(contactRepository.searchPageByUserId(owner.getId(), "%", PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
    }

    @Test
    void searchIsRestrictedToTheOwningUser() {
        User owner = createUser("owner@example.com");
        User other = createUser("other@example.com");
        createContact(owner, "Abdul", "Haseeb");
        createContact(other, "Abdul", "Other");

        assertThat(contactRepository.searchByUserId(owner.getId(), "abdul"))
                .extracting(Contact::getLastName)
                .containsExactly("Haseeb");
    }
}
