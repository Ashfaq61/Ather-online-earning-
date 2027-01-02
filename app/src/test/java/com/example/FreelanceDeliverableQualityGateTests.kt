package com.example

import com.example.automation.android.FreelanceDeliverableQualityGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreelanceDeliverableQualityGateTests {
    @Test
    fun acceptsStructuredDocumentWithoutPlaceholders() {
        val draft = """
            # Small Business Content Plan

            ## Goal
            Provide a practical monthly content plan for a small local business.

            ## Audience
            Customers who need clear product information and simple ways to contact the business.

            ## Weekly plan
            Week one introduces the business and its services. Week two answers common customer questions.
            Week three explains product benefits. Week four shares customer guidance and a clear call to action.

            ## Sample post
            Discover our services and contact us to ask a question. We will help you choose the right option.

            ## Measurement
            Review genuine enquiries, useful comments, and visits to the contact page.

            ## Assumptions and items to confirm
            Confirm the business name, products, preferred language, and approved contact details before publication.

            ## Handover
            Adapt the examples to the client's actual products before use.
        """.trimIndent()
        assertTrue(FreelanceDeliverableQualityGate.check(draft).passed)
    }

    @Test
    fun rejectsShortOrPlaceholderFilledDocuments() {
        assertFalse(FreelanceDeliverableQualityGate.check("# Too short").passed)
        val placeholder = """
            # Draft

            ## Section one
            Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content Useful content 

            TODO: insert here
        """.trimIndent()
        assertFalse(FreelanceDeliverableQualityGate.check(placeholder).passed)
    }
}
