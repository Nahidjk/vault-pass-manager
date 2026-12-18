from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.database import get_db
from app.models import Activity
from app.schemas import ActivityResponse
from app.security import AuthContext, get_current_auth

router = APIRouter(tags=["activity"])


@router.get("/activity", response_model=list[ActivityResponse])
def get_activity(
    auth: AuthContext = Depends(get_current_auth),
    db: Session = Depends(get_db),
):
    return (
        db.query(Activity)
        .filter(Activity.user_id == auth.user.id)
        .order_by(Activity.time.desc())
        .limit(100)
        .all()
    )
