/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers.returns

import base.{MockObligationsConnector, SpecBase}
import connectors.{ObligationsConnector, TaxReturnsConnector}
import controllers.helpers.TaxReturnHelper
import models.returns.{DDInProgressApi, IdDetails, ReturnDisplayApi, ReturnDisplayDetails, SubmittedReturn, TaxReturnObligation}
import org.mockito.ArgumentMatchers.any
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.returns.SubmittedReturnsView
import viewmodels.SubmittedReturnRow
import org.mockito.Mockito.{reset, when}

import java.time.LocalDate
import scala.concurrent.Future

class SubmittedReturnsControllerSpec extends SpecBase with MockObligationsConnector {

  private val mockTaxReturnHelper  = mock[TaxReturnHelper]
  private val mockReturnsConnector = mock[TaxReturnsConnector]

  "SubmittedReturns Controller" - {

    "must return OK and the correct view for a GET with no obligations" in {

      val ob: Seq[TaxReturnObligation] =
        Seq.empty

      mockGetFulfilledObligations(ob)

      val application = applicationBuilder(userAnswers = None).overrides(
        bind[ObligationsConnector].toInstance(mockObligationsConnector)
      ).build()

      running(application) {
        val request = FakeRequest(GET, controllers.amends.routes.SubmittedReturnsController.onPageLoad().url)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[SubmittedReturnsView]
        val expectedRows: Seq[SubmittedReturnRow] = Seq.empty

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(expectedRows)(request, messages(application)).toString

      }
    }

    "must return OK and the correct view for a GET with obligations" in {

      val ob: Seq[TaxReturnObligation] =
        Seq(
          TaxReturnObligation(
            LocalDate.now().minusMonths(3),
            LocalDate.now(),
            LocalDate.now().plusWeeks(4),
            "PK1"
          ),
          TaxReturnObligation(
            LocalDate.now(),
            LocalDate.now().plusWeeks(4),
            LocalDate.now().plusWeeks(8),
            "PK2"
          )
        )

      mockGetFulfilledObligations(ob)

      val returnDisplayDetails: ReturnDisplayDetails = ReturnDisplayDetails(1, 1, 1, 1, 1, 1, 1, 1, 1, 1)
      val submittedReturn: SubmittedReturn = SubmittedReturn(
        0.3,
        ReturnDisplayApi("2019-08-28T09:30:47Z", IdDetails("", ""), Some(charge), returnDisplayDetails)
      )

      when(mockTaxReturnHelper.fetchTaxReturn(any(), any())(any()))
        .thenReturn(Future.successful(submittedReturn))

      when(mockReturnsConnector.ddInProgress(any(), any())(any()))
        .thenReturn(Future.successful(DDInProgressApi(false)))

      val application = applicationBuilder(userAnswers = None).overrides(
        bind[ObligationsConnector].toInstance(mockObligationsConnector),
        bind[TaxReturnHelper].toInstance(mockTaxReturnHelper),
        bind[TaxReturnsConnector].toInstance(mockReturnsConnector)
      ).build()

      val chargeRef = submittedReturn.displayReturnJson.chargeReferenceAsString

      val expectedRows: Seq[SubmittedReturnRow] = Seq(
        SubmittedReturnRow(
          ob(1),
          chargeRef,
          Right(controllers.amends.routes.ViewReturnSummaryController.amendReturn("PK2"))
        ),
        SubmittedReturnRow(
          ob.head,
          chargeRef,
          Right(controllers.amends.routes.ViewReturnSummaryController.amendReturn("PK1"))
        )
      )

      running(application) {
        val request = FakeRequest(GET, controllers.amends.routes.SubmittedReturnsController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[SubmittedReturnsView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(expectedRows)(request, messages(application)).toString

      }
    }
  }
}
