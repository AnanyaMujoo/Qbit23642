package robotparts.electronics;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;

public class Motor extends Electronic {

    protected final DcMotorEx motor;

    public Motor(DcMotorEx m, DcMotor.Direction dir, DcMotor.ZeroPowerBehavior zpb){
        motor = m;
        motor.setDirection(dir);
        motor.setZeroPowerBehavior(zpb);
        motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        motor.setPower(0);
    }
    public PIDFCoefficients getPIDFCoefficients(){
        return motor.getPIDFCoefficients(DcMotor.RunMode.RUN_USING_ENCODER);
    }

    public void setPower(double p){
        if(canMove()){
            motor.setPower(p);
        }
    }

    public double getPower() { return motor.getPower(); }

    @Override
    public void stop(){ setPower(0); }

}
